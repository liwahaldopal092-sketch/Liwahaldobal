'use strict';

const BOOTSTRAPPED_OWNER_EMAIL = 'liwahaldopal092@gmail.com';
const DEFAULT_COMMISSION_PERCENT = 25;
const DISPUTE_TIMEOUT_MS = 120_000;
const OFFICIAL_SUPPORT_UID = '1v1_official_support';
const PLATFORM_UNIT = 'CLUB_POINTS';
const SANDBOX_MODE = 'SANDBOX_POINTS';

class DomainError extends Error {
  constructor(code, message) {
    super(message);
    this.name = 'DomainError';
    this.code = code;
  }
}

function assertAuth(auth) {
  if (!auth || typeof auth.uid !== 'string' || !auth.uid.trim()) {
    throw new DomainError('unauthenticated', 'Google Sign-In authentication is required.');
  }
  return auth.uid.trim();
}

function sanitizeId(raw, fieldName = 'id') {
  if (typeof raw !== 'string') {
    throw new DomainError('invalid-argument', `Missing or invalid ${fieldName}.`);
  }
  const clean = raw.trim();
  if (!clean || clean.length > 128 || !/^[a-zA-Z0-9_-]+$/.test(clean)) {
    throw new DomainError('invalid-argument', `Invalid format for ${fieldName}.`);
  }
  return clean;
}

function parsePositiveInt(val, fieldName, max = 100_000_000) {
  if (typeof val !== 'number' || !Number.isInteger(val) || val <= 0 || val > max) {
    throw new DomainError('invalid-argument', `${fieldName} must be an integer between 1 and ${max}.`);
  }
  return val;
}

function parseNonZeroInt(val, fieldName, maxAbs = 100_000_000) {
  if (typeof val !== 'number' || !Number.isInteger(val) || val === 0 || Math.abs(val) > maxAbs) {
    throw new DomainError('invalid-argument', `${fieldName} must be a non-zero integer.`);
  }
  return val;
}

function isBootstrappedOwner(auth) {
  return Boolean(
    auth &&
    auth.token &&
    auth.token.email_verified === true &&
    typeof auth.token.email === 'string' &&
    auth.token.email.toLowerCase() === BOOTSTRAPPED_OWNER_EMAIL
  );
}

async function assertAdminPermission(tx, db, auth, requiredPermission, { requireSuperAdmin = false, rejectSupport = false } = {}) {
  const uid = assertAuth(auth);
  if (isBootstrappedOwner(auth)) {
    return { uid, role: 'SUPER_ADMIN', isPrimarySuperAdmin: true, permissions: ['ALL_ACCESS'] };
  }
  const adminRef = db.collection('admins').doc(uid);
  const adminSnap = await tx.get(adminRef);
  if (!adminSnap.exists) {
    throw new DomainError('permission-denied', 'Active operator privileges required.');
  }
  const data = adminSnap.data() || {};
  if (data.active !== true) {
    throw new DomainError('permission-denied', 'Operator account is disabled.');
  }
  const role = String(data.role || 'NONE').toUpperCase();
  if (rejectSupport && role === 'SUPPORT') {
    throw new DomainError('permission-denied', 'Support role is not permitted to perform financial operations.');
  }
  if (requireSuperAdmin && role !== 'SUPER_ADMIN') {
    throw new DomainError('permission-denied', 'Primary Super Admin authority is required.');
  }
  if (role === 'SUPER_ADMIN') {
    return { uid, role, isPrimarySuperAdmin: Boolean(data.isPrimarySuperAdmin), permissions: data.permissions || [] };
  }
  const perms = Array.isArray(data.permissions) ? data.permissions : [];
  if (requiredPermission && !perms.includes(requiredPermission) && !perms.includes('ALL_ACCESS')) {
    throw new DomainError('permission-denied', `Missing required permission: ${requiredPermission}`);
  }
  return { uid, role, isPrimarySuperAdmin: false, permissions: perms };
}

function calculateMatchPayout(entryFeePerPlayer, commissionPercent = DEFAULT_COMMISSION_PERCENT) {
  const fee = Math.max(0, Math.trunc(entryFeePerPlayer));
  const pct = Math.min(50, Math.max(0, Math.trunc(commissionPercent)));
  const totalPool = fee * 2;
  const platformFee = Math.floor((totalPool * pct) / 100);
  const winnerReward = totalPool - platformFee;
  return { totalPool, platformFee, winnerReward };
}

function calculateEloDelta(playerRating, opponentRating, outcomeScore, kFactor = 32) {
  const rA = Math.min(5000, Math.max(100, Math.trunc(playerRating || 1200)));
  const rB = Math.min(5000, Math.max(100, Math.trunc(opponentRating || 1200)));
  const expected = 1.0 / (1.0 + Math.pow(10.0, (rB - rA) / 400.0));
  return Math.round(kFactor * (outcomeScore - expected));
}

function assertTestWalletEligible(walletData, label = 'wallet') {
  if (walletData && (walletData.walletMode === 'REAL' || walletData.isRealMoney === true)) {
    throw new DomainError('failed-precondition', `${label} cannot operate in real-money mode during Sandbox Points Testing.`);
  }
}

function writeAuditLog(tx, db, { actorUserId, actorRole, action, targetType, targetId, details, ts, id }) {
  const logId = id || `aud_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
  tx.set(db.collection('admin_audit_logs').doc(logId), {
    actorUserId,
    actorRole: String(actorRole || 'ADMIN'),
    action: String(action || 'ADMIN_ACTION').slice(0, 80),
    targetType: String(targetType || 'SYSTEM').slice(0, 40),
    targetId: String(targetId || 'global').slice(0, 128),
    details: String(details || '').slice(0, 500),
    createdAt: ts,
  });
}

function writeNotification(tx, db, { targetUserId, category, titleAr, titleEn, bodyAr, bodyEn, referenceId, ts, id }) {
  const notifId = id || `ntf_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
  tx.set(db.collection('notifications').doc(notifId), {
    targetUserId,
    category: String(category || 'WALLET_UPDATE').slice(0, 40),
    titleAr: String(titleAr || '').slice(0, 160),
    titleEn: String(titleEn || '').slice(0, 160),
    bodyAr: String(bodyAr || '').slice(0, 500),
    bodyEn: String(bodyEn || '').slice(0, 500),
    referenceId: String(referenceId || '').slice(0, 128),
    isRead: false,
    createdAt: ts,
  });
}

function writePlatformLedger(
  tx,
  db,
  {
    txId,
    uid,
    type,
    points,
    balanceBefore,
    balanceAfter,
    sourceAccount,
    destinationAccount,
    status = 'COMPLETED',
    createdAt,
    idempotencyKey = '',
    referenceId = '',
    description = '',
  }
) {
  const cleanId = String(txId || '').slice(0, 128);
  if (!cleanId) return;
  tx.set(db.collection('platform_ledger').doc(cleanId), {
    txId: cleanId,
    uid: String(uid || ''),
    type: String(type || 'LEDGER_EVENT'),
    points: Math.trunc(points || 0),
    balanceBefore: Math.max(0, Math.trunc(balanceBefore || 0)),
    balanceAfter: Math.max(0, Math.trunc(balanceAfter || 0)),
    sourceAccount: String(sourceAccount || ''),
    destinationAccount: String(destinationAccount || ''),
    status: String(status || 'COMPLETED'),
    createdAt,
    idempotencyKey: String(idempotencyKey || ''),
    referenceId: String(referenceId || ''),
    unit: PLATFORM_UNIT,
    mode: SANDBOX_MODE,
    isRealMoney: false,
    conversionNote: '1 CLUB POINT = 1 Sandbox Unit (Real money disabled)',
    description: String(description || '').slice(0, 240),
  });
}

function buildWalletTxDoc({
  txId,
  uid,
  txRef,
  typeName,
  amount,
  balanceBefore,
  balanceAfter,
  feeAmount = 0,
  pointCategory = 'COMPETITION',
  description,
  status = 'COMPLETED',
  sourceAccount = '',
  destinationAccount = '',
  idempotencyKey = '',
  referenceId = '',
  ts,
}) {
  return {
    txId,
    uid,
    userId: uid,
    txRef,
    type: typeName,
    typeName,
    points: Math.abs(Math.trunc(amount || 0)),
    amount: Math.trunc(amount || 0),
    balanceBefore: Math.max(0, Math.trunc(balanceBefore || 0)),
    balanceAfter: Math.max(0, Math.trunc(balanceAfter || 0)),
    feeAmount: Math.max(0, Math.trunc(feeAmount || 0)),
    pointCategory,
    description: String(description || '').slice(0, 240),
    status,
    sourceAccount,
    destinationAccount,
    idempotencyKey,
    referenceId,
    unit: PLATFORM_UNIT,
    mode: SANDBOX_MODE,
    walletMode: 'TEST',
    isRealMoney: false,
    conversionNote: '1 CLUB POINT = 1 Sandbox Unit (Real money disabled)',
    createdAt: ts,
  };
}

function normalizeWalletDoc(uid, data) {
  const d = data || {};
  assertTestWalletEligible(d, `Wallet(${uid})`);
  const currentPoints = Math.max(0, Math.trunc(d.currentPoints || 0));
  const reservedPoints = Math.min(currentPoints, Math.max(0, Math.trunc(d.reservedPoints || 0)));
  const availablePoints = Math.max(0, currentPoints - reservedPoints);
  return {
    userId: uid,
    currentPoints,
    availablePoints,
    reservedPoints,
    totalEarned: Math.max(0, Math.trunc(d.totalEarned || 0)),
    totalSpent: Math.max(0, Math.trunc(d.totalSpent || 0)),
    purchasedPoints: Math.max(0, Math.trunc(d.purchasedPoints || 0)),
    promoPoints: Math.max(0, Math.trunc(d.promoPoints || 0)),
    competitionPoints: Math.max(0, Math.trunc(d.competitionPoints || 0)),
    walletMode: 'TEST',
    unit: PLATFORM_UNIT,
    mode: SANDBOX_MODE,
    isRealMoney: false,
  };
}

/**
 * Server-authoritative verified package purchase handler.
 * Never credits points unless a real server-side payment verifier confirms the receipt/token.
 */
async function handlePurchasePackage({ db, auth, payload, now, serverTimestamp, verifyReceipt }) {
  const uid = assertAuth(auth);
  const packageId = sanitizeId(payload && payload.packageId, 'packageId');
  const idempotencyKey = sanitizeId(payload && payload.idempotencyKey, 'idempotencyKey');
  const provider = String((payload && payload.provider) || '').trim().toUpperCase();
  if (!['GOOGLE_PLAY', 'SHAM_CASH'].includes(provider)) {
    throw new DomainError('invalid-argument', 'Supported payment providers: GOOGLE_PLAY or SHAM_CASH.');
  }
  const receiptToken = String((payload && payload.receiptToken) || '').trim();
  if (receiptToken.length < 8) {
    throw new DomainError('invalid-argument', 'Valid payment receipt token is required.');
  }
  if (typeof verifyReceipt !== 'function') {
    throw new DomainError(
      'failed-precondition',
      'Payment provider server verification credentials are not configured.'
    );
  }
  const verification = await verifyReceipt({ uid, packageId, provider, receiptToken });
  if (!verification || verification.verified !== true) {
    throw new DomainError(
      'permission-denied',
      (verification && verification.reason) || 'Payment verification failed.'
    );
  }
  const basePoints = parsePositiveInt(verification.points, 'verified.points');
  const bonusPoints = Math.max(0, Math.trunc(verification.bonusPoints || 0));
  const totalGrant = basePoints + bonusPoints;

  const idemDocId = `purchase_${uid}_${idempotencyKey}`;
  const idemRef = db.collection('idempotencyKeys').doc(idemDocId);
  const walletRef = db.collection('wallets').doc(uid);
  const txDocId = `pur_${idempotencyKey}`;
  const txRef = walletRef.collection('transactions').doc(txDocId);

  return db.runTransaction(async (tx) => {
    const existingIdem = await tx.get(idemRef);
    if (existingIdem.exists) {
      return { idempotentReplay: true, ...(existingIdem.data().result || {}) };
    }
    const walletSnap = await tx.get(walletRef);
    const wallet = normalizeWalletDoc(uid, walletSnap.exists ? walletSnap.data() : null);
    const nextCurrent = wallet.currentPoints + totalGrant;
    const nextAvail = nextCurrent - wallet.reservedPoints;
    const ts = serverTimestamp();

    const nextWalletFields = {
      currentPoints: nextCurrent,
      availablePoints: nextAvail,
      reservedPoints: wallet.reservedPoints,
      totalEarned: wallet.totalEarned + totalGrant,
      totalSpent: wallet.totalSpent,
      purchasedPoints: wallet.purchasedPoints + basePoints,
      promoPoints: wallet.promoPoints + bonusPoints,
      competitionPoints: wallet.competitionPoints,
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    };
    if (!walletSnap.exists) {
      tx.set(walletRef, { userId: uid, ...nextWalletFields, createdAt: ts });
    } else {
      tx.update(walletRef, nextWalletFields);
    }

    const txRefCode = `TX-PUR-${idempotencyKey.slice(0, 12).toUpperCase()}`;
    const desc = `Verified ${provider} purchase (${packageId}: +${basePoints} CLUB POINTS, +${bonusPoints} bonus)`;
    const txRecord = buildWalletTxDoc({
      txId: txDocId,
      uid,
      txRef: txRefCode,
      typeName: 'VERIFIED_PACKAGE_PURCHASE',
      amount: totalGrant,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      pointCategory: 'PURCHASED',
      description: desc,
      status: 'COMPLETED',
      sourceAccount: `PAYMENT_${provider}`,
      destinationAccount: uid,
      idempotencyKey,
      referenceId: packageId,
      ts,
    });
    tx.set(txRef, txRecord);
    writePlatformLedger(tx, db, {
      txId: txDocId,
      uid,
      type: 'VERIFIED_PACKAGE_PURCHASE',
      points: totalGrant,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      sourceAccount: `PAYMENT_${provider}`,
      destinationAccount: uid,
      status: 'COMPLETED',
      createdAt: ts,
      idempotencyKey,
      referenceId: packageId,
      description: desc,
    });

    const result = {
      txId: txDocId,
      txRef: txRefCode,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      credited: totalGrant,
      unit: PLATFORM_UNIT,
    };
    tx.set(idemRef, { uid, action: 'purchasePackage', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
}

async function handleSubmitShamCashVerification({ db, auth, payload, now, serverTimestamp }) {
  const uid = assertAuth(auth);
  const amountPoints = parsePositiveInt(payload && payload.amountPoints, 'amountPoints', 10_000_000);
  const idempotencyKey = sanitizeId(payload && payload.idempotencyKey, 'idempotencyKey');
  const evidenceNote = String((payload && payload.evidenceNote) || '').trim();
  if (evidenceNote.length < 4 || evidenceNote.length > 240) {
    throw new DomainError('invalid-argument', 'Evidence reference must be between 4 and 240 characters.');
  }

  const idemRef = db.collection('idempotencyKeys').doc(`sham_req_${uid}_${idempotencyKey}`);
  const walletRef = db.collection('wallets').doc(uid);
  const txId = `sham_${idempotencyKey}`;
  const txRef = walletRef.collection('transactions').doc(txId);

  return db.runTransaction(async (tx) => {
    const existingIdem = await tx.get(idemRef);
    if (existingIdem.exists) {
      return { idempotentReplay: true, ...(existingIdem.data().result || {}) };
    }
    const walletSnap = await tx.get(walletRef);
    const wallet = normalizeWalletDoc(uid, walletSnap.exists ? walletSnap.data() : null);
    const ts = serverTimestamp();

    if (!walletSnap.exists) {
      tx.set(walletRef, { userId: uid, ...wallet, createdAt: ts, updatedAt: ts });
    }
    const txRefCode = `SHAM-REQ-${idempotencyKey.slice(0, 10).toUpperCase()}`;
    const desc = `Points verification request: ${evidenceNote}`.slice(0, 240);
    const txDoc = buildWalletTxDoc({
      txId,
      uid,
      txRef: txRefCode,
      typeName: 'SHAM_CASH_REQUEST',
      amount: amountPoints,
      balanceBefore: wallet.currentPoints,
      balanceAfter: wallet.currentPoints,
      pointCategory: 'PURCHASED',
      description: desc,
      status: 'PENDING_REVIEW',
      sourceAccount: 'EXTERNAL_SHAM_CASH_PENDING',
      destinationAccount: uid,
      idempotencyKey,
      referenceId: txRefCode,
      ts,
    });
    tx.set(txRef, txDoc);
    const result = { txId, txRef: txRefCode, status: 'PENDING_REVIEW', unit: PLATFORM_UNIT };
    tx.set(idemRef, { uid, action: 'submitShamCashVerification', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
}

async function handleAdminReviewShamCash({ db, auth, payload, now, serverTimestamp }) {
  const targetUid = sanitizeId(payload && payload.targetUid, 'targetUid');
  const txId = sanitizeId(payload && payload.txId, 'txId');
  const approve = Boolean(payload && payload.approve);
  const reviewNote = String((payload && payload.reviewNote) || '').trim().slice(0, 160);

  const walletRef = db.collection('wallets').doc(targetUid);
  const reqRef = walletRef.collection('transactions').doc(txId);
  const decisionTxId = `sham_rev_${txId}`;
  const decisionTxRef = walletRef.collection('transactions').doc(decisionTxId);

  return db.runTransaction(async (tx) => {
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_WALLET_ECONOMY', { rejectSupport: true });
    const reqSnap = await tx.get(reqRef);
    if (!reqSnap.exists) {
      throw new DomainError('not-found', 'Verification request not found.');
    }
    const reqData = reqSnap.data() || {};
    if (reqData.typeName !== 'SHAM_CASH_REQUEST') {
      throw new DomainError('failed-precondition', 'Referenced transaction is not a verification request.');
    }
    const existingDecision = await tx.get(decisionTxRef);
    if (existingDecision.exists) {
      return { idempotentReplay: true, ...(existingDecision.data()) };
    }
    if (reqData.status !== 'PENDING_REVIEW') {
      throw new DomainError('failed-precondition', 'Request has already been reviewed.');
    }

    const walletSnap = await tx.get(walletRef);
    const wallet = normalizeWalletDoc(targetUid, walletSnap.exists ? walletSnap.data() : null);
    const ts = serverTimestamp();
    const creditAmount = approve ? parsePositiveInt(reqData.amount, 'request.amount', 10_000_000) : 0;
    const nextCurrent = wallet.currentPoints + creditAmount;
    const nextAvail = nextCurrent - wallet.reservedPoints;

    if (approve) {
      const nextWalletFields = {
        currentPoints: nextCurrent,
        availablePoints: nextAvail,
        reservedPoints: wallet.reservedPoints,
        totalEarned: wallet.totalEarned + creditAmount,
        totalSpent: wallet.totalSpent,
        purchasedPoints: wallet.purchasedPoints + creditAmount,
        promoPoints: wallet.promoPoints,
        competitionPoints: wallet.competitionPoints,
        walletMode: 'TEST',
        unit: PLATFORM_UNIT,
        mode: SANDBOX_MODE,
        isRealMoney: false,
        updatedAt: ts,
      };
      if (!walletSnap.exists) {
        tx.set(walletRef, { userId: targetUid, ...nextWalletFields, createdAt: ts });
      } else {
        tx.update(walletRef, nextWalletFields);
      }
    }

    const decisionStatus = approve ? 'COMPLETED' : 'REJECTED';
    const desc = `${approve ? 'Approved' : 'Rejected'} points grant (${reqData.txRef})${reviewNote ? `: ${reviewNote}` : ''} by ${actor.uid}`.slice(0, 240);
    const decisionDoc = buildWalletTxDoc({
      txId: decisionTxId,
      uid: targetUid,
      txRef: `SHAM-DEC-${txId.slice(0, 10).toUpperCase()}`,
      typeName: 'SHAM_CASH_DECISION',
      amount: creditAmount,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      pointCategory: 'PURCHASED',
      description: desc,
      status: decisionStatus,
      sourceAccount: 'ADMIN_VERIFIED_CREDIT',
      destinationAccount: targetUid,
      idempotencyKey: decisionTxId,
      referenceId: txId,
      ts,
    });
    tx.set(decisionTxRef, decisionDoc);
    if (approve) {
      writePlatformLedger(tx, db, {
        txId: decisionTxId,
        uid: targetUid,
        type: 'SHAM_CASH_DECISION',
        points: creditAmount,
        balanceBefore: wallet.currentPoints,
        balanceAfter: nextCurrent,
        sourceAccount: 'ADMIN_VERIFIED_CREDIT',
        destinationAccount: targetUid,
        status: 'COMPLETED',
        createdAt: ts,
        idempotencyKey: decisionTxId,
        referenceId: txId,
        description: desc,
      });
    }
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: approve ? 'APPROVE_SHAM_CASH' : 'REJECT_SHAM_CASH',
      targetType: 'WALLET',
      targetId: targetUid,
      details: `${reqData.txRef} amount=${creditAmount} CLUB_POINTS note=${reviewNote}`,
      ts,
      id: `aud_sham_${txId}`,
    });
    writeNotification(tx, db, {
      targetUserId: targetUid,
      category: 'WALLET_UPDATE',
      titleAr: approve ? 'تمت الموافقة على طلب النقاط' : 'تم رفض طلب النقاط',
      titleEn: approve ? 'CLUB POINTS Request Approved' : 'CLUB POINTS Request Rejected',
      bodyAr: approve ? `تمت إضافة ${creditAmount} نقطة نادي إلى محفظتك.` : `تم رفض الطلب ${reqData.txRef}.`,
      bodyEn: approve ? `${creditAmount} CLUB POINTS credited to your wallet.` : `Request ${reqData.txRef} was rejected.`,
      referenceId: decisionTxRef.id,
      ts,
      id: `ntf_sham_${txId}`,
    });
    return {
      idempotentReplay: false,
      status: decisionStatus,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      credited: creditAmount,
      unit: PLATFORM_UNIT,
    };
  });
}

async function handleAdminAdjustWallet({ db, auth, payload, now, serverTimestamp }) {
  const targetUid = sanitizeId(payload && payload.targetUid, 'targetUid');
  const idempotencyKey = sanitizeId(payload && payload.idempotencyKey, 'idempotencyKey');
  const delta = parseNonZeroInt(payload && payload.delta, 'delta', 10_000_000);
  const category = String((payload && payload.category) || 'PROMO').trim().toUpperCase();
  if (!['PURCHASED', 'PROMO', 'COMPETITION'].includes(category)) {
    throw new DomainError('invalid-argument', 'category must be PURCHASED, PROMO, or COMPETITION.');
  }
  const reason = String((payload && payload.reason) || 'Admin wallet adjustment').trim().slice(0, 200);

  const idemRef = db.collection('idempotencyKeys').doc(`adm_adj_${targetUid}_${idempotencyKey}`);
  const walletRef = db.collection('wallets').doc(targetUid);
  const txId = `adm_${idempotencyKey}`;
  const txRef = walletRef.collection('transactions').doc(txId);

  return db.runTransaction(async (tx) => {
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_WALLET_ECONOMY', { rejectSupport: true });
    const existingIdem = await tx.get(idemRef);
    if (existingIdem.exists) {
      return { idempotentReplay: true, ...(existingIdem.data().result || {}) };
    }
    const walletSnap = await tx.get(walletRef);
    const wallet = normalizeWalletDoc(targetUid, walletSnap.exists ? walletSnap.data() : null);

    const nextCurrent = wallet.currentPoints + delta;
    if (nextCurrent < wallet.reservedPoints || nextCurrent < 0) {
      throw new DomainError(
        'failed-precondition',
        `Insufficient unlocked balance for debit (current=${wallet.currentPoints}, reserved=${wallet.reservedPoints}, delta=${delta}).`
      );
    }
    const nextAvail = nextCurrent - wallet.reservedPoints;
    const ts = serverTimestamp();

    const nextFields = {
      currentPoints: nextCurrent,
      availablePoints: nextAvail,
      reservedPoints: wallet.reservedPoints,
      totalEarned: wallet.totalEarned + (delta > 0 ? delta : 0),
      totalSpent: wallet.totalSpent + (delta < 0 ? Math.abs(delta) : 0),
      purchasedPoints: Math.max(0, wallet.purchasedPoints + (category === 'PURCHASED' ? delta : 0)),
      promoPoints: Math.max(0, wallet.promoPoints + (category === 'PROMO' ? delta : 0)),
      competitionPoints: Math.max(0, wallet.competitionPoints + (category === 'COMPETITION' ? delta : 0)),
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    };
    if (!walletSnap.exists) {
      tx.set(walletRef, { userId: targetUid, ...nextFields, createdAt: ts });
    } else {
      tx.update(walletRef, nextFields);
    }

    const txRefCode = `TX-ADM-${idempotencyKey.slice(0, 10).toUpperCase()}`;
    const desc = `[CLUB POINTS] ${reason} (by ${actor.uid})`.slice(0, 240);
    const txRecord = buildWalletTxDoc({
      txId,
      uid: targetUid,
      txRef: txRefCode,
      typeName: 'ADMIN_ADJUSTMENT',
      amount: delta,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      pointCategory: category,
      description: desc,
      status: 'COMPLETED',
      sourceAccount: delta > 0 ? `ADMIN_${actor.uid}` : targetUid,
      destinationAccount: delta > 0 ? targetUid : `ADMIN_${actor.uid}`,
      idempotencyKey,
      referenceId: txId,
      ts,
    });
    tx.set(txRef, txRecord);
    writePlatformLedger(tx, db, {
      txId,
      uid: targetUid,
      type: delta > 0 ? 'ADMIN_CREDIT' : 'ADMIN_DEBIT',
      points: delta,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      sourceAccount: delta > 0 ? `ADMIN_${actor.uid}` : targetUid,
      destinationAccount: delta > 0 ? targetUid : `ADMIN_${actor.uid}`,
      status: 'COMPLETED',
      createdAt: ts,
      idempotencyKey,
      referenceId: txId,
      description: desc,
    });
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: delta > 0 ? 'ADMIN_POINTS_CREDIT' : 'ADMIN_POINTS_DEDUCT',
      targetType: 'WALLET',
      targetId: targetUid,
      details: `delta=${delta} CLUB_POINTS category=${category} reason=${reason}`,
      ts,
      id: `aud_adm_${idempotencyKey}`,
    });
    writeNotification(tx, db, {
      targetUserId: targetUid,
      category: 'WALLET_UPDATE',
      titleAr: delta > 0 ? 'إضافة نقاط نادي' : 'خصم نقاط نادي',
      titleEn: delta > 0 ? 'CLUB POINTS Credited' : 'CLUB POINTS Deducted',
      bodyAr: `تعديل إداري بمقدار ${delta >= 0 ? `+${delta}` : delta} نقطة نادي: ${reason}`,
      bodyEn: `Admin adjustment of ${delta >= 0 ? `+${delta}` : delta} CLUB POINTS: ${reason}`,
      referenceId: txId,
      ts,
      id: `ntf_adm_${idempotencyKey}`,
    });

    const result = {
      txId,
      txRef: txRefCode,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      delta,
      unit: PLATFORM_UNIT,
    };
    tx.set(idemRef, { uid: actor.uid, action: 'adminAdjustWallet', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
}

async function handleReserveMatchEntry({ db, auth, payload, serverTimestamp }) {
  const uid = assertAuth(auth);
  const matchId = sanitizeId(payload && payload.matchId, 'matchId');
  const entryFee = parsePositiveInt(payload && payload.entryFee, 'entryFee', 1_000_000);
  const gameId = String((payload && payload.gameId) || 'match').trim().slice(0, 40);

  const walletRef = db.collection('wallets').doc(uid);
  const txId = `res_${matchId}`;
  const resTxRef = walletRef.collection('transactions').doc(txId);

  return db.runTransaction(async (tx) => {
    const existing = await tx.get(resTxRef);
    if (existing.exists && existing.data() && existing.data().status !== 'RELEASED') {
      return { idempotentReplay: true, reserved: entryFee };
    }
    const walletSnap = await tx.get(walletRef);
    if (!walletSnap.exists) {
      throw new DomainError('failed-precondition', 'Player wallet not found.');
    }
    const wallet = normalizeWalletDoc(uid, walletSnap.data());
    if (wallet.availablePoints < entryFee) {
      throw new DomainError(
        'failed-precondition',
        `Insufficient CLUB POINTS balance (available=${wallet.availablePoints}, required=${entryFee}).`
      );
    }
    const nextReserved = wallet.reservedPoints + entryFee;
    const nextAvail = wallet.currentPoints - nextReserved;
    const ts = serverTimestamp();

    tx.update(walletRef, {
      availablePoints: nextAvail,
      reservedPoints: nextReserved,
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    });
    tx.set(resTxRef, {
      ...buildWalletTxDoc({
        txId,
        uid,
        txRef: txId,
        typeName: 'MATCH_ENTRY_RESERVE',
        amount: 0,
        balanceBefore: wallet.currentPoints,
        balanceAfter: wallet.currentPoints,
        pointCategory: 'COMPETITION',
        description: `[CLUB POINTS] Reserved ${entryFee} points for ${gameId}`,
        status: 'PENDING_REVIEW',
        sourceAccount: uid,
        destinationAccount: `ESCROW_${matchId}`,
        idempotencyKey: txId,
        referenceId: matchId,
        ts,
      }),
      reservedAmount: entryFee,
    });
    return { idempotentReplay: false, reserved: entryFee, availableAfter: nextAvail };
  });
}

function resolveHoldStatus(resMatchSnap, resQueueSnap) {
  const hasMatchRes = Boolean(
    resMatchSnap && resMatchSnap.exists && resMatchSnap.data() && resMatchSnap.data().status !== 'RELEASED'
  );
  const hasQueueRes = Boolean(
    resQueueSnap && resQueueSnap.exists && resQueueSnap.data() && resQueueSnap.data().status !== 'RELEASED'
  );
  return { hasMatchRes, hasQueueRes, hasActiveHold: hasMatchRes || hasQueueRes };
}

function updatePlayerStatsTx(tx, pubRef, pubSnap, oppPubSnap, { won, draw, isRanked, ts }) {
  if (!pubSnap || !pubSnap.exists) return null;
  const pub = pubSnap.data() || {};
  const oppPub = oppPubSnap && oppPubSnap.exists ? oppPubSnap.data() : null;
  const curXp = Math.max(0, Math.trunc(pub.xp || 0));
  const curElo = Math.trunc(pub.eloRating || 1200);
  const oppElo = Math.trunc((oppPub && oppPub.eloRating) || 1200);
  const xpGain = won ? 120 : draw ? 65 : 40;
  const nextXp = curXp + xpGain;
  const nextLevel = Math.min(200, Math.max(1, 1 + Math.floor(nextXp / 250)));
  const eloDelta = isRanked ? calculateEloDelta(curElo, oppElo, won ? 1.0 : draw ? 0.5 : 0.0) : 0;
  const nextElo = Math.min(5000, Math.max(100, curElo + eloDelta));
  tx.update(pubRef, {
    level: nextLevel,
    xp: nextXp,
    eloRating: nextElo,
    wins: Math.max(0, Math.trunc(pub.wins || 0)) + (won ? 1 : 0),
    losses: Math.max(0, Math.trunc(pub.losses || 0)) + (!won && !draw ? 1 : 0),
    winStreak: won
      ? Math.max(0, Math.trunc(pub.winStreak || 0)) + 1
      : draw
        ? Math.max(0, Math.trunc(pub.winStreak || 0))
        : 0,
    updatedAt: ts,
  });
  return nextElo;
}

/**
 * Shared atomic two-sided match settlement executed strictly inside a Firestore transaction.
 * Guarantees:
 * - Mutual agreement or authorized dispute/timeout decision
 * - Verified entry holds on BOTH wallets for paid matches (never mints unreserved points)
 * - Exact 25% integer floor platform fee credited to platform_treasury & platform_ledger
 * - Atomic dual-wallet update + stats update + settledMatchId lock
 */
async function settleMatchAtomicallyInTx(tx, db, {
  matchRef,
  matchId,
  match,
  callerUid,
  hostScoreFinal,
  guestScoreFinal,
  nextHostReport,
  nextGuestReport,
  ts,
  resolutionNote = '',
}) {
  const hostUid = match.hostUid;
  const guestUid = match.guestUid;
  const cleanGameId = match.gameId ? String(match.gameId).replace(/[^a-zA-Z0-9_-]/g, '_') : '';

  const hostWalletRef = db.collection('wallets').doc(hostUid);
  const guestWalletRef = db.collection('wallets').doc(guestUid);
  const hostPubRef = db.collection('users_public').doc(hostUid);
  const guestPubRef = db.collection('users_public').doc(guestUid);

  const hostResMatchRef = hostWalletRef.collection('transactions').doc(`res_${matchId}`);
  const guestResMatchRef = guestWalletRef.collection('transactions').doc(`res_${matchId}`);
  const hostResQueueRef = cleanGameId ? hostWalletRef.collection('transactions').doc(`res_q_${cleanGameId}_${hostUid}`) : null;
  const guestResQueueRef = cleanGameId ? guestWalletRef.collection('transactions').doc(`res_q_${cleanGameId}_${guestUid}`) : null;

  const hostPayoutRef = hostWalletRef.collection('transactions').doc(`payout_${matchId}`);
  const guestPayoutRef = guestWalletRef.collection('transactions').doc(`payout_${matchId}`);
  const treasuryRef = db.collection('platform_treasury').doc('club_points');

  const [
    hostWalletSnap,
    guestWalletSnap,
    hostPubSnap,
    guestPubSnap,
    hostResMatchSnap,
    guestResMatchSnap,
    hostResQueueSnap,
    guestResQueueSnap,
    hostPayoutSnap,
    guestPayoutSnap,
    treasurySnap,
  ] = await Promise.all([
    tx.get(hostWalletRef),
    tx.get(guestWalletRef),
    tx.get(hostPubRef),
    tx.get(guestPubRef),
    tx.get(hostResMatchRef),
    tx.get(guestResMatchRef),
    hostResQueueRef ? tx.get(hostResQueueRef) : Promise.resolve({ exists: false }),
    guestResQueueRef ? tx.get(guestResQueueRef) : Promise.resolve({ exists: false }),
    tx.get(hostPayoutRef),
    tx.get(guestPayoutRef),
    tx.get(treasuryRef),
  ]);

  const entryFee = Math.max(0, Math.trunc(match.entryFeePerPlayer || 0));
  const isPaid = match.mode !== 'PRACTICE' && entryFee > 0;
  const hostHold = resolveHoldStatus(hostResMatchSnap, hostResQueueSnap);
  const guestHold = resolveHoldStatus(guestResMatchSnap, guestResQueueSnap);

  const hostWallet = normalizeWalletDoc(hostUid, hostWalletSnap.exists ? hostWalletSnap.data() : null);
  const guestWallet = normalizeWalletDoc(guestUid, guestWalletSnap.exists ? guestWalletSnap.data() : null);

  if (isPaid) {
    if (!hostWalletSnap.exists || !guestWalletSnap.exists) {
      throw new DomainError('failed-precondition', 'Both players must have initialized wallets for paid match settlement.');
    }
    if (!hostHold.hasActiveHold || !guestHold.hasActiveHold) {
      throw new DomainError(
        'failed-precondition',
        'Both players must have verified entry holds before settlement.'
      );
    }
    if (hostWallet.reservedPoints < entryFee || guestWallet.reservedPoints < entryFee) {
      throw new DomainError(
        'failed-precondition',
        'Escrow reservation amount mismatch; cannot settle match.'
      );
    }
  }

  const winnerUidFinal = hostScoreFinal > guestScoreFinal
    ? hostUid
    : guestScoreFinal > hostScoreFinal
      ? guestUid
      : '';
  const draw = winnerUidFinal === '';
  const { totalPool, platformFee, winnerReward } = calculateMatchPayout(entryFee, DEFAULT_COMMISSION_PERCENT);

  const hostWon = winnerUidFinal === hostUid;
  const guestWon = winnerUidFinal === guestUid;
  const hostNetDelta = !isPaid ? 0 : hostWon ? (winnerReward - entryFee) : draw ? 0 : -entryFee;
  const guestNetDelta = !isPaid ? 0 : guestWon ? (winnerReward - entryFee) : draw ? 0 : -entryFee;

  const hostNextReserved = isPaid ? Math.max(0, hostWallet.reservedPoints - entryFee) : hostWallet.reservedPoints;
  const hostNextCurrent = Math.max(hostNextReserved, Math.max(0, hostWallet.currentPoints + hostNetDelta));
  const hostNextAvail = Math.max(0, hostNextCurrent - hostNextReserved);

  const guestNextReserved = isPaid ? Math.max(0, guestWallet.reservedPoints - entryFee) : guestWallet.reservedPoints;
  const guestNextCurrent = Math.max(guestNextReserved, Math.max(0, guestWallet.currentPoints + guestNetDelta));
  const guestNextAvail = Math.max(0, guestNextCurrent - guestNextReserved);

  if (isPaid) {
    tx.update(hostWalletRef, {
      currentPoints: hostNextCurrent,
      availablePoints: hostNextAvail,
      reservedPoints: hostNextReserved,
      totalEarned: hostWallet.totalEarned + (hostWon ? winnerReward : 0),
      totalSpent: hostWallet.totalSpent + (draw ? 0 : entryFee),
      competitionPoints: Math.max(0, hostWallet.competitionPoints + hostNetDelta),
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    });
    tx.update(guestWalletRef, {
      currentPoints: guestNextCurrent,
      availablePoints: guestNextAvail,
      reservedPoints: guestNextReserved,
      totalEarned: guestWallet.totalEarned + (guestWon ? winnerReward : 0),
      totalSpent: guestWallet.totalSpent + (draw ? 0 : entryFee),
      competitionPoints: Math.max(0, guestWallet.competitionPoints + guestNetDelta),
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    });

    if (hostHold.hasMatchRes) tx.update(hostResMatchRef, { status: 'RELEASED' });
    else if (hostHold.hasQueueRes && hostResQueueRef) tx.update(hostResQueueRef, { status: 'RELEASED' });

    if (guestHold.hasMatchRes) tx.update(guestResMatchRef, { status: 'RELEASED' });
    else if (guestHold.hasQueueRes && guestResQueueRef) tx.update(guestResQueueRef, { status: 'RELEASED' });
  }

  const perPlayerSummary = [
    {
      uid: hostUid,
      won: hostWon,
      netDelta: hostNetDelta,
      walletBefore: hostWallet.currentPoints,
      walletAfter: hostNextCurrent,
      payoutRef: hostPayoutRef,
      payoutSnap: hostPayoutSnap,
    },
    {
      uid: guestUid,
      won: guestWon,
      netDelta: guestNetDelta,
      walletBefore: guestWallet.currentPoints,
      walletAfter: guestNextCurrent,
      payoutRef: guestPayoutRef,
      payoutSnap: guestPayoutSnap,
    },
  ];

  for (const p of perPlayerSummary) {
    if (!p.payoutSnap.exists) {
      const desc = p.won
        ? `[CLUB POINTS] ${match.gameId} win (+${winnerReward} points | 25% fee ${platformFee})`
        : draw
          ? `[CLUB POINTS] ${match.gameId} draw (entry hold released)`
          : `[CLUB POINTS] ${match.gameId} match (-${entryFee} points)`;
      tx.set(p.payoutRef, buildWalletTxDoc({
        txId: `payout_${matchId}`,
        uid: p.uid,
        txRef: `payout_${matchId}`,
        typeName: p.won ? 'MATCH_REWARD_PAYOUT' : draw ? 'REFUND' : 'MATCH_ENTRY_RESERVE',
        amount: p.netDelta,
        balanceBefore: p.walletBefore,
        balanceAfter: p.walletAfter,
        feeAmount: isPaid && !draw ? platformFee : 0,
        pointCategory: 'COMPETITION',
        description: desc,
        status: 'COMPLETED',
        sourceAccount: p.won ? `ESCROW_${matchId}` : p.uid,
        destinationAccount: p.won ? p.uid : `ESCROW_${matchId}`,
        idempotencyKey: `payout_${matchId}_${p.uid}`,
        referenceId: matchId,
        ts,
      }));
      writePlatformLedger(tx, db, {
        txId: `match_${matchId}_${p.uid}`,
        uid: p.uid,
        type: p.won ? 'MATCH_REWARD_PAYOUT' : draw ? 'MATCH_DRAW_RELEASE' : 'MATCH_ENTRY_SETTLED',
        points: p.netDelta,
        balanceBefore: p.walletBefore,
        balanceAfter: p.walletAfter,
        sourceAccount: p.won ? `ESCROW_${matchId}` : p.uid,
        destinationAccount: p.won ? p.uid : `ESCROW_${matchId}`,
        status: 'COMPLETED',
        createdAt: ts,
        idempotencyKey: `match_${matchId}_${p.uid}`,
        referenceId: matchId,
        description: desc,
      });
    }

    if (isPaid) {
      writeNotification(tx, db, {
        targetUserId: p.uid,
        category: 'MATCH_SETTLEMENT',
        titleAr: p.won ? 'فوز في مباراة مصنّفة' : draw ? 'تعادل في مباراة مصنّفة' : 'نتيجة مباراة مصنّفة',
        titleEn: p.won ? 'Ranked Match Victory' : draw ? 'Ranked Match Draw' : 'Ranked Match Settled',
        bodyAr: p.won
          ? `ربحت ${winnerReward} نقطة نادي بعد عمولة المنصة 25%.`
          : draw
            ? 'تم إرجاع رسوم الدخول بالكامل.'
            : `تم تسوية رسوم الدخول (${entryFee} نقطة نادي).`,
        bodyEn: p.won
          ? `You won ${winnerReward} CLUB POINTS after 25% platform fee.`
          : draw
            ? 'Your entry fee hold was released.'
            : `Match settled (${entryFee} CLUB POINTS entry).`,
        referenceId: matchId,
        ts,
        id: `ntf_settle_${matchId}_${p.uid}`,
      });
    }
  }

  if (isPaid && !draw && platformFee > 0) {
    const prevTreasury = treasurySnap.exists ? (treasurySnap.data() || {}) : {};
    const prevCommission = Math.max(0, Math.trunc(prevTreasury.totalCommissionPoints || 0));
    const prevVolume = Math.max(0, Math.trunc(prevTreasury.totalPoolVolume || 0));
    const prevCount = Math.max(0, Math.trunc(prevTreasury.settledPaidMatches || 0));
    const nextCommission = prevCommission + platformFee;
    const treasuryFields = {
      totalCommissionPoints: nextCommission,
      totalPoolVolume: prevVolume + totalPool,
      settledPaidMatches: prevCount + 1,
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    };
    if (!treasurySnap.exists) {
      tx.set(treasuryRef, { ...treasuryFields, createdAt: ts });
    } else {
      tx.update(treasuryRef, treasuryFields);
    }
    writePlatformLedger(tx, db, {
      txId: `fee_${matchId}`,
      uid: 'PLATFORM_TREASURY',
      type: 'PLATFORM_COMMISSION',
      points: platformFee,
      balanceBefore: prevCommission,
      balanceAfter: nextCommission,
      sourceAccount: `ESCROW_${matchId}`,
      destinationAccount: 'PLATFORM_TREASURY',
      status: 'COMPLETED',
      createdAt: ts,
      idempotencyKey: `fee_${matchId}`,
      referenceId: matchId,
      description: `25% platform commission (${platformFee} / ${totalPool} CLUB POINTS)`,
    });
  }

  const isRanked = match.mode === 'RANKED';
  const hostNextElo = updatePlayerStatsTx(tx, hostPubRef, hostPubSnap, guestPubSnap, {
    won: hostWon,
    draw,
    isRanked,
    ts,
  });
  const guestNextElo = updatePlayerStatsTx(tx, guestPubRef, guestPubSnap, hostPubSnap, {
    won: guestWon,
    draw,
    isRanked,
    ts,
  });

  const matchUpdate = {
    hostScore: hostScoreFinal,
    guestScore: guestScoreFinal,
    hostSubmitted: true,
    guestSubmitted: true,
    winnerUid: winnerUidFinal,
    status: 'COMPLETED',
    settledMatchId: matchId,
    settledAt: ts,
    platformFeeApplied: isPaid && !draw ? platformFee : 0,
    winnerRewardApplied: isPaid && !draw ? winnerReward : 0,
    stateSeq: Math.max(0, Math.trunc(match.stateSeq || 0)) + 1,
    updatedAt: ts,
  };
  if (nextHostReport) matchUpdate.hostReport = nextHostReport;
  if (nextGuestReport) matchUpdate.guestReport = nextGuestReport;
  if (resolutionNote) matchUpdate.resolutionNote = resolutionNote;
  tx.update(matchRef, matchUpdate);

  const callerIsHost = callerUid === hostUid;
  return {
    idempotentReplay: false,
    settled: true,
    awaitConfirmation: false,
    disputed: false,
    status: 'COMPLETED',
    winnerUid: winnerUidFinal,
    hostScore: hostScoreFinal,
    guestScore: guestScoreFinal,
    netDelta: callerIsHost ? hostNetDelta : guestNetDelta,
    balanceAfter: callerIsHost ? hostNextCurrent : guestNextCurrent,
    nextElo: callerIsHost ? hostNextElo : guestNextElo,
    platformFee: isPaid && !draw ? platformFee : 0,
    winnerReward: isPaid && !draw ? winnerReward : 0,
    unit: PLATFORM_UNIT,
  };
}

/**
 * Two-party confirmed match settlement (anti-cheating & anti-minting).
 * - Single-player submission transitions match to AWAITING_CONFIRMATION (NO payout).
 * - Mutual agreement executes atomic dual-wallet settlement with 25% fee ledger.
 * - Score disagreement transitions match to DISPUTED and freezes escrow holds.
 */
async function handleSettleMatch({ db, auth, payload, now = () => Date.now(), serverTimestamp }) {
  const uid = assertAuth(auth);
  const matchId = sanitizeId(payload && payload.matchId, 'matchId');
  const myScore = Math.max(0, Math.trunc((payload && payload.myScore) || 0));
  const opponentScore = Math.max(0, Math.trunc((payload && payload.opponentScore) || 0));

  const matchRef = db.collection('match_sessions').doc(matchId);

  return db.runTransaction(async (tx) => {
    const matchSnap = await tx.get(matchRef);
    if (!matchSnap.exists) {
      throw new DomainError('not-found', 'Match session not found.');
    }
    const match = matchSnap.data() || {};
    const participants = Array.isArray(match.participantUids) ? match.participantUids : [];
    if (!participants.includes(uid)) {
      throw new DomainError('permission-denied', 'Caller is not a participant in this match.');
    }
    if (match.status === 'CANCELLED') {
      throw new DomainError('failed-precondition', 'Match session was cancelled.');
    }

    if (match.status === 'COMPLETED' || match.settledMatchId === matchId) {
      const callerWalletSnap = await tx.get(db.collection('wallets').doc(uid));
      const callerPayoutSnap = await tx.get(db.collection('wallets').doc(uid).collection('transactions').doc(`payout_${matchId}`));
      const payoutData = callerPayoutSnap.exists ? callerPayoutSnap.data() : {};
      const walletData = callerWalletSnap.exists ? callerWalletSnap.data() : {};
      return {
        idempotentReplay: true,
        settled: true,
        awaitConfirmation: false,
        disputed: false,
        status: 'COMPLETED',
        winnerUid: String(match.winnerUid || ''),
        hostScore: Math.max(0, Math.trunc(match.hostScore || 0)),
        guestScore: Math.max(0, Math.trunc(match.guestScore || 0)),
        netDelta: Math.trunc(payoutData.amount || 0),
        balanceAfter: Math.max(0, Math.trunc(walletData.currentPoints || 0)),
        unit: PLATFORM_UNIT,
      };
    }

    if (match.status === 'DISPUTED') {
      return {
        idempotentReplay: true,
        settled: false,
        awaitConfirmation: false,
        disputed: true,
        status: 'DISPUTED',
        winnerUid: '',
        unit: PLATFORM_UNIT,
      };
    }

    const isHost = match.hostUid === uid;
    const callerAlreadySubmitted = isHost ? Boolean(match.hostSubmitted) : Boolean(match.guestSubmitted);
    if (callerAlreadySubmitted && match.status === 'AWAITING_CONFIRMATION') {
      return {
        idempotentReplay: true,
        settled: false,
        awaitConfirmation: true,
        disputed: false,
        status: 'AWAITING_CONFIRMATION',
        hostSubmitted: Boolean(match.hostSubmitted),
        guestSubmitted: Boolean(match.guestSubmitted),
        unit: PLATFORM_UNIT,
      };
    }

    const ts = serverTimestamp();
    const submitTimeMs = typeof now === 'function' ? now() : Date.now();
    const myReport = {
      uid,
      myScore,
      opponentScore,
      hostScore: isHost ? myScore : opponentScore,
      guestScore: isHost ? opponentScore : myScore,
      submittedAtMs: submitTimeMs,
    };

    const nextHostReport = isHost ? myReport : (match.hostReport || null);
    const nextGuestReport = !isHost ? myReport : (match.guestReport || null);
    const nextHostSubmitted = isHost || Boolean(match.hostSubmitted);
    const nextGuestSubmitted = !isHost || Boolean(match.guestSubmitted);

    if (!nextHostSubmitted || !nextGuestSubmitted || !nextHostReport || !nextGuestReport) {
      tx.update(matchRef, {
        status: 'AWAITING_CONFIRMATION',
        hostSubmitted: nextHostSubmitted,
        guestSubmitted: nextGuestSubmitted,
        hostReport: nextHostReport,
        guestReport: nextGuestReport,
        firstSubmittedAtMs: match.firstSubmittedAtMs || submitTimeMs,
        stateSeq: Math.max(0, Math.trunc(match.stateSeq || 0)) + 1,
        updatedAt: ts,
      });
      return {
        idempotentReplay: false,
        settled: false,
        awaitConfirmation: true,
        disputed: false,
        status: 'AWAITING_CONFIRMATION',
        hostSubmitted: nextHostSubmitted,
        guestSubmitted: nextGuestSubmitted,
        winnerUid: '',
        unit: PLATFORM_UNIT,
      };
    }

    const reportsAgree =
      Math.trunc(nextHostReport.hostScore) === Math.trunc(nextGuestReport.hostScore) &&
      Math.trunc(nextHostReport.guestScore) === Math.trunc(nextGuestReport.guestScore);

    if (!reportsAgree) {
      tx.update(matchRef, {
        status: 'DISPUTED',
        hostSubmitted: true,
        guestSubmitted: true,
        hostReport: nextHostReport,
        guestReport: nextGuestReport,
        disputedAtMs: submitTimeMs,
        stateSeq: Math.max(0, Math.trunc(match.stateSeq || 0)) + 1,
        updatedAt: ts,
      });
      tx.set(db.collection('match_disputes').doc(matchId), {
        matchId,
        hostUid: match.hostUid,
        guestUid: match.guestUid,
        participantUids: participants,
        gameId: match.gameId || '',
        entryFeePerPlayer: Math.max(0, Math.trunc(match.entryFeePerPlayer || 0)),
        hostReport: nextHostReport,
        guestReport: nextGuestReport,
        status: 'OPEN',
        createdAt: ts,
        updatedAt: ts,
      });
      for (const pUid of participants) {
        writeNotification(tx, db, {
          targetUserId: pUid,
          category: 'MATCH_DISPUTE',
          titleAr: 'تعارض نتيجة المباراة — تم تجميد الحجز',
          titleEn: 'Match Score Conflict — Escrow Held',
          bodyAr: 'اختلفت نتائج اللاعبين وتم تعليق التسوية لحين المراجعة الإدارية.',
          bodyEn: 'Reported scores did not match; entry holds remain frozen pending review.',
          referenceId: matchId,
          ts,
          id: `ntf_disp_${matchId}_${pUid}`,
        });
      }
      writeAuditLog(tx, db, {
        actorUserId: uid,
        actorRole: 'SYSTEM',
        action: 'MATCH_RESULT_CONFLICT',
        targetType: 'MATCH',
        targetId: matchId,
        details: `Host reported ${nextHostReport.hostScore}:${nextHostReport.guestScore}; Guest reported ${nextGuestReport.hostScore}:${nextGuestReport.guestScore}`,
        ts,
        id: `aud_disp_${matchId}`,
      });
      return {
        idempotentReplay: false,
        settled: false,
        awaitConfirmation: false,
        disputed: true,
        status: 'DISPUTED',
        winnerUid: '',
        unit: PLATFORM_UNIT,
      };
    }

    return settleMatchAtomicallyInTx(tx, db, {
      matchRef,
      matchId,
      match,
      callerUid: uid,
      hostScoreFinal: Math.trunc(nextHostReport.hostScore),
      guestScoreFinal: Math.trunc(nextHostReport.guestScore),
      nextHostReport,
      nextGuestReport,
      ts,
    });
  });
}

async function handleResolveMatchDispute({ db, auth, payload, now = () => Date.now(), serverTimestamp }) {
  const callerUid = assertAuth(auth);
  const matchId = sanitizeId(payload && payload.matchId, 'matchId');
  const outcome = String((payload && payload.outcome) || '').trim().toUpperCase();
  const reason = String((payload && payload.reason) || 'Authoritative match resolution').trim().slice(0, 200);
  const timeoutMode = Boolean(payload && payload.timeoutClaim);

  if (!['HOST_WIN', 'GUEST_WIN', 'DRAW_REFUND', 'CANCEL_REFUND'].includes(outcome)) {
    throw new DomainError('invalid-argument', 'outcome must be HOST_WIN, GUEST_WIN, DRAW_REFUND, or CANCEL_REFUND.');
  }

  const matchRef = db.collection('match_sessions').doc(matchId);
  const disputeRef = db.collection('match_disputes').doc(matchId);

  return db.runTransaction(async (tx) => {
    const matchSnap = await tx.get(matchRef);
    if (!matchSnap.exists) {
      throw new DomainError('not-found', 'Match session not found.');
    }
    const match = matchSnap.data() || {};
    if (match.status === 'COMPLETED' || match.settledMatchId === matchId) {
      return { idempotentReplay: true, settled: true, status: 'COMPLETED', winnerUid: String(match.winnerUid || '') };
    }
    if (match.status === 'CANCELLED') {
      return { idempotentReplay: true, settled: false, status: 'CANCELLED' };
    }

    let actorInfo = null;
    if (timeoutMode) {
      const participants = Array.isArray(match.participantUids) ? match.participantUids : [];
      if (!participants.includes(callerUid)) {
        throw new DomainError('permission-denied', 'Caller is not a participant in this match.');
      }
      if (match.status !== 'AWAITING_CONFIRMATION') {
        throw new DomainError('failed-precondition', 'Timeout claim is only valid while awaiting opponent confirmation.');
      }
      const isHost = callerUid === match.hostUid;
      if ((isHost && match.guestSubmitted) || (!isHost && match.hostSubmitted)) {
        throw new DomainError('failed-precondition', 'Both players already submitted reports.');
      }
      const submittedOnlyByCaller = isHost ? Boolean(match.hostSubmitted) : Boolean(match.guestSubmitted);
      if (!submittedOnlyByCaller) {
        throw new DomainError('failed-precondition', 'Only the submitted participant can claim no-show timeout.');
      }
      const elapsedMs = (typeof now === 'function' ? now() : Date.now()) - Math.trunc(match.firstSubmittedAtMs || 0);
      if (elapsedMs < DISPUTE_TIMEOUT_MS) {
        throw new DomainError('failed-precondition', `Opponent confirmation window still active (${Math.ceil((DISPUTE_TIMEOUT_MS - elapsedMs) / 1000)}s remaining).`);
      }
    } else {
      actorInfo = await assertAdminPermission(tx, db, auth, 'MANAGE_WALLET_ECONOMY', { rejectSupport: true });
    }

    const ts = serverTimestamp();
    const disputeSnap = await tx.get(disputeRef);

    if (outcome === 'CANCEL_REFUND') {
      const refundResult = await refundMatchParticipantsInTx(tx, db, {
        matchRef,
        matchId,
        match,
        reason,
        ts,
      });
      if (disputeSnap.exists) {
        tx.update(disputeRef, { status: 'RESOLVED', resolution: outcome, resolvedBy: actorInfo ? actorInfo.uid : callerUid, reason, updatedAt: ts });
      }
      return { ...refundResult, resolution: outcome };
    }

    if (outcome === 'DRAW_REFUND') {
      const res = await settleMatchAtomicallyInTx(tx, db, {
        matchRef,
        matchId,
        match,
        callerUid,
        hostScoreFinal: 1,
        guestScoreFinal: 1,
        ts,
        resolutionNote: reason,
      });
      if (disputeSnap.exists) {
        tx.update(disputeRef, { status: 'RESOLVED', resolution: outcome, resolvedBy: actorInfo ? actorInfo.uid : callerUid, reason, updatedAt: ts });
      }
      return res;
    }

    const hostScoreFinal = outcome === 'HOST_WIN'
      ? Math.max(1, Math.trunc((match.hostReport && match.hostReport.hostScore) || 1))
      : 0;
    const guestScoreFinal = outcome === 'GUEST_WIN'
      ? Math.max(1, Math.trunc((match.guestReport && match.guestReport.guestScore) || 1))
      : 0;

    const settled = await settleMatchAtomicallyInTx(tx, db, {
      matchRef,
      matchId,
      match,
      callerUid,
      hostScoreFinal,
      guestScoreFinal,
      ts,
      resolutionNote: reason,
    });
    if (disputeSnap.exists) {
      tx.update(disputeRef, {
        status: 'RESOLVED',
        resolution: outcome,
        resolvedBy: actorInfo ? actorInfo.uid : callerUid,
        reason,
        updatedAt: ts,
      });
    }
    writeAuditLog(tx, db, {
      actorUserId: actorInfo ? actorInfo.uid : callerUid,
      actorRole: actorInfo ? actorInfo.role : 'TIMEOUT_AUTO',
      action: `RESOLVE_DISPUTE_${outcome}`,
      targetType: 'MATCH',
      targetId: matchId,
      details: reason,
      ts,
      id: `aud_res_${matchId}`,
    });
    return settled;
  });
}

async function handleAdminSetAccountStatus({ db, auth, payload, serverTimestamp }) {
  const targetUid = sanitizeId(payload && payload.targetUid, 'targetUid');
  const nextStatus = String((payload && payload.accountStatus) || '').trim().toUpperCase();
  if (!['ACTIVE', 'SUSPENDED', 'BANNED'].includes(nextStatus)) {
    throw new DomainError('invalid-argument', 'accountStatus must be ACTIVE, SUSPENDED, or BANNED.');
  }

  return db.runTransaction(async (tx) => {
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_USERS');
    if (targetUid === actor.uid) {
      throw new DomainError('permission-denied', 'Cannot modify your own operator account status.');
    }
    const targetAdminSnap = await tx.get(db.collection('admins').doc(targetUid));
    if (targetAdminSnap.exists) {
      const adm = targetAdminSnap.data() || {};
      if (adm.isPrimarySuperAdmin === true || String(adm.role || '').toUpperCase() === 'SUPER_ADMIN') {
        throw new DomainError('permission-denied', 'Primary Super Admin account is permanently protected.');
      }
      if (actor.role !== 'SUPER_ADMIN') {
        throw new DomainError('permission-denied', 'Only Primary Super Admin may suspend or reinstate administrators.');
      }
    }
    const privRef = db.collection('users_private').doc(targetUid);
    const privSnap = await tx.get(privRef);
    if (!privSnap.exists) {
      throw new DomainError('not-found', 'Target user private profile not found.');
    }
    const ts = serverTimestamp();
    tx.update(privRef, {
      accountStatus: nextStatus,
      updatedAt: ts,
    });
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: `ACCOUNT_STATUS_${nextStatus}`,
      targetType: 'USER',
      targetId: targetUid,
      details: `Account status changed to ${nextStatus}`,
      ts,
    });
    return { targetUid, accountStatus: nextStatus };
  });
}

async function handleAttemptRealWithdrawal({ db, auth, payload, serverTimestamp }) {
  const uid = assertAuth(auth);
  const amount = Math.max(0, Math.trunc((payload && payload.amount) || 0));
  const ts = serverTimestamp();
  await db.runTransaction(async (tx) => {
    writeAuditLog(tx, db, {
      actorUserId: uid,
      actorRole: 'PLAYER',
      action: 'BLOCKED_REAL_WITHDRAWAL',
      targetType: 'WALLET',
      targetId: uid,
      details: `Blocked real-money withdrawal attempt (amount=${amount}) in Sandbox Points Mode`,
      ts,
    });
  });
  throw new DomainError('permission-denied', 'Real-money withdrawals are disabled during Sandbox Points Testing Mode.');
}

async function handleRequestTestTopUp({ db, auth, payload, now, serverTimestamp }) {
  const uid = assertAuth(auth);
  const amount = parsePositiveInt(payload && payload.amount, 'amount', 10_000_000);
  const idempotencyKey = sanitizeId(payload && payload.idempotencyKey, 'idempotencyKey');
  const note = String((payload && payload.note) || 'CLUB POINTS credit request').trim().slice(0, 240);
  const reqId = `topup_${idempotencyKey}`;
  const reqRef = db.collection('test_topup_requests').doc(reqId);
  const idemRef = db.collection('idempotencyKeys').doc(`topup_req_${uid}_${idempotencyKey}`);
  const pubRef = db.collection('users_public').doc(uid);

  return db.runTransaction(async (tx) => {
    const existingIdem = await tx.get(idemRef);
    if (existingIdem.exists) {
      return { idempotentReplay: true, ...(existingIdem.data().result || {}) };
    }
    const pubSnap = await tx.get(pubRef);
    const username = pubSnap.exists && pubSnap.data().username ? String(pubSnap.data().username) : uid;
    const ts = serverTimestamp();
    const docData = {
      userId: uid,
      username,
      amount,
      note: note || 'CLUB POINTS credit request',
      status: 'PENDING_REVIEW',
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      reviewedBy: null,
      reviewNote: null,
      createdAt: ts,
      updatedAt: ts,
      reviewedAt: null,
    };
    tx.set(reqRef, docData);
    const result = { requestId: reqId, status: 'PENDING_REVIEW', amount, walletMode: 'TEST', unit: PLATFORM_UNIT };
    tx.set(idemRef, { uid, action: 'requestTestTopUp', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
}

async function handleAdminReviewTestTopUp({ db, auth, payload, now, serverTimestamp }) {
  const requestId = sanitizeId(payload && payload.requestId, 'requestId');
  const approve = Boolean(payload && payload.approve);
  const reviewNote = String((payload && payload.reviewNote) || '').trim().slice(0, 240);

  const reqRef = db.collection('test_topup_requests').doc(requestId);
  const idemRef = db.collection('idempotencyKeys').doc(`rev_topup_${requestId}`);

  return db.runTransaction(async (tx) => {
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_WALLET_ECONOMY', { rejectSupport: true });
    const existingIdem = await tx.get(idemRef);
    if (existingIdem.exists) {
      return { idempotentReplay: true, ...(existingIdem.data().result || {}) };
    }
    const reqSnap = await tx.get(reqRef);
    if (!reqSnap.exists) {
      throw new DomainError('not-found', 'Points request not found.');
    }
    const reqData = reqSnap.data() || {};
    assertTestWalletEligible(reqData, 'TopUpRequest');
    if (reqData.status !== 'PENDING_REVIEW') {
      throw new DomainError('failed-precondition', 'Points request has already been reviewed.');
    }
    const targetUid = sanitizeId(reqData.userId, 'request.userId');
    const creditAmount = approve ? parsePositiveInt(reqData.amount, 'request.amount', 10_000_000) : 0;
    const walletRef = db.collection('wallets').doc(targetUid);
    const walletSnap = await tx.get(walletRef);
    const wallet = normalizeWalletDoc(targetUid, walletSnap.exists ? walletSnap.data() : null);
    const nextCurrent = wallet.currentPoints + creditAmount;
    const nextAvail = nextCurrent - wallet.reservedPoints;
    const ts = serverTimestamp();

    if (approve) {
      const nextWalletFields = {
        currentPoints: nextCurrent,
        availablePoints: nextAvail,
        reservedPoints: wallet.reservedPoints,
        totalEarned: wallet.totalEarned + creditAmount,
        totalSpent: wallet.totalSpent,
        purchasedPoints: wallet.purchasedPoints,
        promoPoints: wallet.promoPoints + creditAmount,
        competitionPoints: wallet.competitionPoints,
        walletMode: 'TEST',
        unit: PLATFORM_UNIT,
        mode: SANDBOX_MODE,
        isRealMoney: false,
        updatedAt: ts,
      };
      if (!walletSnap.exists) {
        tx.set(walletRef, { userId: targetUid, ...nextWalletFields, createdAt: ts });
      } else {
        tx.update(walletRef, nextWalletFields);
      }
      const txDocId = `topup_tx_${requestId}`;
      const txRefCode = `PTS-TOPUP-${requestId.slice(0, 10).toUpperCase()}`;
      const desc = `[CLUB POINTS] Approved points allocation (${reqData.note})${reviewNote ? ` • ${reviewNote}` : ''}`.slice(0, 240);
      tx.set(walletRef.collection('transactions').doc(txDocId), buildWalletTxDoc({
        txId: txDocId,
        uid: targetUid,
        txRef: txRefCode,
        typeName: 'TEST_TOPUP_REQUEST',
        amount: creditAmount,
        balanceBefore: wallet.currentPoints,
        balanceAfter: nextCurrent,
        pointCategory: 'PROMO',
        description: desc,
        status: 'COMPLETED',
        sourceAccount: `ADMIN_${actor.uid}`,
        destinationAccount: targetUid,
        idempotencyKey: requestId,
        referenceId: requestId,
        ts,
      }));
      writePlatformLedger(tx, db, {
        txId: txDocId,
        uid: targetUid,
        type: 'POINTS_REQUEST_APPROVED',
        points: creditAmount,
        balanceBefore: wallet.currentPoints,
        balanceAfter: nextCurrent,
        sourceAccount: `ADMIN_${actor.uid}`,
        destinationAccount: targetUid,
        status: 'COMPLETED',
        createdAt: ts,
        idempotencyKey: requestId,
        referenceId: requestId,
        description: desc,
      });
    }

    const nextReqStatus = approve ? 'APPROVED' : 'REJECTED';
    tx.update(reqRef, {
      status: nextReqStatus,
      reviewedBy: actor.uid,
      reviewNote: reviewNote || (approve ? 'Approved CLUB POINTS allocation' : 'Rejected by Finance Admin'),
      reviewedAt: ts,
      updatedAt: ts,
    });
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: approve ? 'APPROVE_TEST_TOPUP' : 'REJECT_TEST_TOPUP',
      targetType: 'WALLET',
      targetId: targetUid,
      details: `req=${requestId} amount=${reqData.amount} CLUB_POINTS status=${nextReqStatus}`,
      ts,
      id: `aud_topup_${requestId}`,
    });
    writeNotification(tx, db, {
      targetUserId: targetUid,
      category: 'WALLET_UPDATE',
      titleAr: approve ? 'اعتماد شحن نقاط النادي' : 'رفض طلب نقاط النادي',
      titleEn: approve ? 'CLUB POINTS Request Approved' : 'CLUB POINTS Request Rejected',
      bodyAr: approve ? `تمت إضافة ${creditAmount} نقطة نادي إلى محفظتك.` : `تم رفض طلب النقاط بقيمة ${reqData.amount}.`,
      bodyEn: approve ? `${creditAmount} CLUB POINTS credited to your wallet.` : `Your CLUB POINTS request (${reqData.amount}) was rejected.`,
      referenceId: requestId,
      ts,
      id: `ntf_topup_${requestId}`,
    });

    const result = {
      requestId,
      status: nextReqStatus,
      credited: creditAmount,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      unit: PLATFORM_UNIT,
    };
    tx.set(idemRef, { uid: actor.uid, action: 'adminReviewTestTopUp', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
}

/**
 * Resolves a player transfer recipient server-side by UID or @username without creating synthetic/missing wallets or accounts.
 */
async function resolveRecipientUidFromQuery(db, rawQuery) {
  const cleaned = String(rawQuery || '').trim();
  if (!cleaned) {
    throw new DomainError('invalid-argument', 'Recipient username or UID is required.');
  }
  const normalizedUsername = cleaned.startsWith('@') ? cleaned.slice(1).trim().toLowerCase() : cleaned.toLowerCase();
  // Try exact UID doc lookup first when string looks like valid document ID
  if (/^[a-zA-Z0-9_-]{1,128}$/.test(cleaned) && !cleaned.startsWith('@')) {
    const directSnap = await db.collection('users_public').doc(cleaned).get();
    if (directSnap.exists) {
      return { uid: cleaned, pub: directSnap.data() || {} };
    }
  }
  // Exact match on username field via Firestore query if available
  const usersCol = db.collection('users_public');
  if (typeof usersCol.where === 'function') {
    const exactSnap = await usersCol.where('username', '==', cleaned.replace(/^@/, '')).limit(5).get();
    if (exactSnap && !exactSnap.empty) {
      const doc = exactSnap.docs[0];
      return { uid: doc.id, pub: doc.data() || {} };
    }
  }
  // Fallback case-insensitive match when collection supports iteration/query
  if (typeof usersCol.limit === 'function') {
    const snap = await usersCol.limit(500).get();
    if (snap && Array.isArray(snap.docs)) {
      const found = snap.docs.find((d) => {
        const data = d.data() || {};
        return String(data.username || '').trim().toLowerCase() === normalizedUsername ||
          String(d.id).toLowerCase() === normalizedUsername;
      });
      if (found) {
        return { uid: found.id, pub: found.data() || {} };
      }
    }
  }
  throw new DomainError('not-found', `Recipient account not found for "${cleaned}".`);
}

async function handleResolveTransferRecipient({ db, auth, payload }) {
  const callerUid = assertAuth(auth);
  const query = String((payload && (payload.recipientQuery || payload.toUid || payload.username)) || '').trim();
  const resolved = await resolveRecipientUidFromQuery(db, query);
  const toUid = resolved.uid;
  if (toUid === callerUid) {
    throw new DomainError('invalid-argument', 'Self-transfer is not allowed.');
  }
  if (toUid === OFFICIAL_SUPPORT_UID) {
    throw new DomainError('invalid-argument', 'Official support system account cannot receive transfers.');
  }
  if (resolved.pub && resolved.pub.isBot === true) {
    throw new DomainError('failed-precondition', 'Bot accounts cannot receive transfers.');
  }
  const [privSnap, walletSnap] = await Promise.all([
    db.collection('users_private').doc(toUid).get(),
    db.collection('wallets').doc(toUid).get(),
  ]);
  const accountStatus = privSnap.exists && privSnap.data().accountStatus
    ? String(privSnap.data().accountStatus).toUpperCase()
    : 'ACTIVE';
  if (accountStatus !== 'ACTIVE') {
    throw new DomainError('failed-precondition', 'Recipient account is suspended or inactive.');
  }
  if (!walletSnap.exists) {
    throw new DomainError('failed-precondition', 'Recipient wallet has not been initialized yet.');
  }
  assertTestWalletEligible(walletSnap.data(), 'RecipientWallet');
  return {
    uid: toUid,
    username: String(resolved.pub.username || toUid),
    displayName: String(resolved.pub.displayName || resolved.pub.username || toUid),
    avatarTag: String(resolved.pub.avatarTag || '1V'),
    photoUrl: resolved.pub.photoUrl || '',
    accountStatus,
    hasWallet: true,
    unit: PLATFORM_UNIT,
  };
}

async function handleInternalTestTransfer({ db, auth, payload, now, serverTimestamp }) {
  const fromUid = assertAuth(auth);
  let toUid = payload && payload.toUid ? sanitizeId(payload.toUid, 'toUid') : '';
  const recipientQuery = String((payload && payload.recipientQuery) || '').trim();
  if (!toUid && recipientQuery) {
    const resolved = await resolveRecipientUidFromQuery(db, recipientQuery);
    toUid = sanitizeId(resolved.uid, 'toUid');
  }
  if (!toUid) {
    throw new DomainError('invalid-argument', 'Missing or invalid recipient.');
  }
  if (fromUid === toUid) {
    throw new DomainError('invalid-argument', 'Self-transfer is not allowed.');
  }
  if (toUid === OFFICIAL_SUPPORT_UID) {
    throw new DomainError('invalid-argument', 'Official support system account cannot receive transfers.');
  }
  const amount = parsePositiveInt(payload && payload.amount, 'amount', 10_000_000);
  const idempotencyKey = sanitizeId(payload && payload.idempotencyKey, 'idempotencyKey');
  const note = String((payload && payload.note) || 'Internal CLUB POINTS transfer').trim().slice(0, 160);

  const idemRef = db.collection('idempotencyKeys').doc(`xfer_${fromUid}_${idempotencyKey}`);
  const senderWalletRef = db.collection('wallets').doc(fromUid);
  const receiverWalletRef = db.collection('wallets').doc(toUid);
  const receiverPubRef = db.collection('users_public').doc(toUid);
  const senderPrivRef = db.collection('users_private').doc(fromUid);
  const receiverPrivRef = db.collection('users_private').doc(toUid);

  return db.runTransaction(async (tx) => {
    const existingIdem = await tx.get(idemRef);
    if (existingIdem.exists) {
      return { idempotentReplay: true, ...(existingIdem.data().result || {}) };
    }
    const [senderWalletSnap, receiverWalletSnap, receiverPubSnap, senderPrivSnap, receiverPrivSnap] = await Promise.all([
      tx.get(senderWalletRef),
      tx.get(receiverWalletRef),
      tx.get(receiverPubRef),
      tx.get(senderPrivRef),
      tx.get(receiverPrivRef),
    ]);
    if (!receiverPubSnap.exists) {
      throw new DomainError('not-found', 'Recipient player account does not exist.');
    }
    if (receiverPubSnap.data() && receiverPubSnap.data().isBot === true) {
      throw new DomainError('failed-precondition', 'Bot accounts cannot receive transfers.');
    }
    if (senderPrivSnap.exists && senderPrivSnap.data().accountStatus && senderPrivSnap.data().accountStatus !== 'ACTIVE') {
      throw new DomainError('permission-denied', 'Sender account is not active.');
    }
    if (receiverPrivSnap.exists && receiverPrivSnap.data().accountStatus && receiverPrivSnap.data().accountStatus !== 'ACTIVE') {
      throw new DomainError('failed-precondition', 'Recipient account is suspended or inactive.');
    }
    if (!senderWalletSnap.exists) {
      throw new DomainError('failed-precondition', 'Sender wallet not found.');
    }
    if (!receiverWalletSnap.exists) {
      throw new DomainError('failed-precondition', 'Recipient wallet not found. Cannot auto-create missing wallets.');
    }
    const senderWallet = normalizeWalletDoc(fromUid, senderWalletSnap.data());
    const receiverWallet = normalizeWalletDoc(toUid, receiverWalletSnap.data());

    if (senderWallet.availablePoints < amount) {
      throw new DomainError(
        'failed-precondition',
        `Insufficient unlocked balance (available=${senderWallet.availablePoints}, required=${amount}).`
      );
    }

    const ts = serverTimestamp();
    const senderNextCurrent = senderWallet.currentPoints - amount;
    const senderNextAvail = senderNextCurrent - senderWallet.reservedPoints;
    const receiverNextCurrent = receiverWallet.currentPoints + amount;
    const receiverNextAvail = receiverNextCurrent - receiverWallet.reservedPoints;

    tx.update(senderWalletRef, {
      currentPoints: senderNextCurrent,
      availablePoints: senderNextAvail,
      reservedPoints: senderWallet.reservedPoints,
      totalSpent: senderWallet.totalSpent + amount,
      promoPoints: Math.max(0, senderWallet.promoPoints - Math.min(senderWallet.promoPoints, amount)),
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    });
    tx.update(receiverWalletRef, {
      currentPoints: receiverNextCurrent,
      availablePoints: receiverNextAvail,
      reservedPoints: receiverWallet.reservedPoints,
      totalEarned: receiverWallet.totalEarned + amount,
      totalSpent: receiverWallet.totalSpent,
      purchasedPoints: receiverWallet.purchasedPoints,
      promoPoints: receiverWallet.promoPoints + amount,
      competitionPoints: receiverWallet.competitionPoints,
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    });

    const receiverName = (receiverPubSnap.data() && receiverPubSnap.data().username) || toUid;
    const txOutId = `xfer_out_${idempotencyKey}`;
    const txInId = `xfer_in_${idempotencyKey}`;
    const txRefCode = `TX-XFER-${idempotencyKey.slice(0, 10).toUpperCase()}`;

    const outDesc = `[CLUB POINTS] Transfer to ${receiverName}: ${note}`.slice(0, 240);
    const inDesc = `[CLUB POINTS] Transfer from ${fromUid}: ${note}`.slice(0, 240);

    tx.set(senderWalletRef.collection('transactions').doc(txOutId), buildWalletTxDoc({
      txId: txOutId,
      uid: fromUid,
      txRef: txRefCode,
      typeName: 'INTERNAL_TEST_TRANSFER_OUT',
      amount: -amount,
      balanceBefore: senderWallet.currentPoints,
      balanceAfter: senderNextCurrent,
      pointCategory: 'PROMO',
      description: outDesc,
      status: 'COMPLETED',
      sourceAccount: fromUid,
      destinationAccount: toUid,
      idempotencyKey,
      referenceId: txRefCode,
      ts,
    }));
    tx.set(receiverWalletRef.collection('transactions').doc(txInId), buildWalletTxDoc({
      txId: txInId,
      uid: toUid,
      txRef: txRefCode,
      typeName: 'INTERNAL_TEST_TRANSFER_IN',
      amount,
      balanceBefore: receiverWallet.currentPoints,
      balanceAfter: receiverNextCurrent,
      pointCategory: 'PROMO',
      description: inDesc,
      status: 'COMPLETED',
      sourceAccount: fromUid,
      destinationAccount: toUid,
      idempotencyKey,
      referenceId: txRefCode,
      ts,
    }));
    writePlatformLedger(tx, db, {
      txId: `xfer_${idempotencyKey}`,
      uid: fromUid,
      type: 'INTERNAL_POINTS_TRANSFER',
      points: amount,
      balanceBefore: senderWallet.currentPoints,
      balanceAfter: senderNextCurrent,
      sourceAccount: fromUid,
      destinationAccount: toUid,
      status: 'COMPLETED',
      createdAt: ts,
      idempotencyKey,
      referenceId: txRefCode,
      description: outDesc,
    });

    writeNotification(tx, db, {
      targetUserId: toUid,
      category: 'WALLET_UPDATE',
      titleAr: 'استلام تحويل نقاط نادي',
      titleEn: 'CLUB POINTS Transfer Received',
      bodyAr: `استلمت ${amount} نقطة نادي (${note}).`,
      bodyEn: `You received ${amount} CLUB POINTS (${note}).`,
      referenceId: txInId,
      ts,
      id: `ntf_xfer_${idempotencyKey}`,
    });

    const result = {
      txRef: txRefCode,
      fromUid,
      toUid,
      receiverUsername: receiverName,
      amount,
      senderBalanceAfter: senderNextCurrent,
      receiverBalanceAfter: receiverNextCurrent,
      unit: PLATFORM_UNIT,
    };
    tx.set(idemRef, { uid: fromUid, action: 'internalTestTransfer', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
}

async function refundMatchParticipantsInTx(tx, db, { matchRef, matchId, match, reason, ts }) {
  const participants = Array.isArray(match.participantUids) ? match.participantUids : [];
  const entryFee = Math.max(0, Math.trunc(match.entryFeePerPlayer || 0));
  const refundedUids = [];
  let anyReplay = true;
  const cleanGameId = match.gameId ? String(match.gameId).replace(/[^a-zA-Z0-9_-]/g, '_') : '';

  const perPlayerReads = await Promise.all(
    participants.map(async (pUid) => {
      const wRef = db.collection('wallets').doc(pUid);
      const resRef = wRef.collection('transactions').doc(`res_${matchId}`);
      const resQueueRef = cleanGameId ? wRef.collection('transactions').doc(`res_q_${cleanGameId}_${pUid}`) : null;
      const refRef = wRef.collection('transactions').doc(`refund_${matchId}`);
      const payRef = wRef.collection('transactions').doc(`payout_${matchId}`);
      const [wSnap, resSnap, resQueueSnap, refSnap, paySnap] = await Promise.all([
        tx.get(wRef),
        tx.get(resRef),
        resQueueRef ? tx.get(resQueueRef) : Promise.resolve({ exists: false }),
        tx.get(refRef),
        tx.get(payRef),
      ]);
      return { pUid, wRef, resRef, resSnap, resQueueRef, resQueueSnap, refRef, refSnap, paySnap, wSnap };
    })
  );

  if (match.status !== 'CANCELLED') {
    tx.update(matchRef, { status: 'CANCELLED', updatedAt: ts });
  }

  for (const p of perPlayerReads) {
    if (p.refSnap.exists) {
      refundedUids.push(p.pUid);
      continue;
    }
    anyReplay = false;
    const { hasMatchRes, hasQueueRes } = resolveHoldStatus(p.resSnap, p.resQueueSnap);
    if ((!hasMatchRes && !hasQueueRes) || p.paySnap.exists || !p.wSnap.exists || entryFee <= 0) {
      continue;
    }
    const wallet = normalizeWalletDoc(p.pUid, p.wSnap.data());
    const releaseAmt = Math.min(wallet.reservedPoints, entryFee);
    tx.update(p.wRef, {
      availablePoints: wallet.availablePoints + releaseAmt,
      reservedPoints: wallet.reservedPoints - releaseAmt,
      walletMode: 'TEST',
      unit: PLATFORM_UNIT,
      mode: SANDBOX_MODE,
      isRealMoney: false,
      updatedAt: ts,
    });
    if (hasMatchRes) {
      tx.update(p.resRef, { status: 'RELEASED' });
    } else if (hasQueueRes && p.resQueueRef) {
      tx.update(p.resQueueRef, { status: 'RELEASED' });
    }
    const desc = `[CLUB POINTS] Match cancelled refund (${releaseAmt} released): ${reason}`.slice(0, 240);
    tx.set(p.refRef, buildWalletTxDoc({
      txId: `refund_${matchId}`,
      uid: p.pUid,
      txRef: `REF-${matchId.slice(0, 12).toUpperCase()}`,
      typeName: 'REFUND',
      amount: 0,
      balanceBefore: wallet.currentPoints,
      balanceAfter: wallet.currentPoints,
      pointCategory: 'COMPETITION',
      description: desc,
      status: 'COMPLETED',
      sourceAccount: `ESCROW_${matchId}`,
      destinationAccount: p.pUid,
      idempotencyKey: `refund_${matchId}_${p.pUid}`,
      referenceId: matchId,
      ts,
    }));
    writePlatformLedger(tx, db, {
      txId: `refund_${matchId}_${p.pUid}`,
      uid: p.pUid,
      type: 'MATCH_HOLD_REFUNDED',
      points: releaseAmt,
      balanceBefore: wallet.currentPoints,
      balanceAfter: wallet.currentPoints,
      sourceAccount: `ESCROW_${matchId}`,
      destinationAccount: p.pUid,
      status: 'COMPLETED',
      createdAt: ts,
      idempotencyKey: `refund_${matchId}_${p.pUid}`,
      referenceId: matchId,
      description: desc,
    });
    writeNotification(tx, db, {
      targetUserId: p.pUid,
      category: 'WALLET_UPDATE',
      titleAr: 'إرجاع رصيد مباراة ملغاة',
      titleEn: 'Match Hold Refunded',
      bodyAr: `تم فك حجز ${releaseAmt} نقطة نادي بعد إلغاء المباراة.`,
      bodyEn: `${releaseAmt} CLUB POINTS reservation was released after match cancellation.`,
      referenceId: matchId,
      ts,
      id: `ntf_ref_${matchId}_${p.pUid}`,
    });
    refundedUids.push(p.pUid);
  }

  return {
    idempotentReplay: anyReplay && refundedUids.length === participants.length,
    matchId,
    status: 'CANCELLED',
    refundedUids,
    refundedPerPlayer: entryFee,
  };
}

async function handleCancelMatchAndRefund({ db, auth, payload, serverTimestamp }) {
  const uid = assertAuth(auth);
  const matchId = sanitizeId(payload && payload.matchId, 'matchId');
  const reason = String((payload && payload.reason) || 'Match cancelled before completion').trim().slice(0, 160);
  const isQueueHold = matchId.startsWith('q_');
  const matchRef = db.collection('match_sessions').doc(matchId);

  return db.runTransaction(async (tx) => {
    const matchSnap = await tx.get(matchRef);
    const ts = serverTimestamp();

    if (!matchSnap.exists) {
      if (!isQueueHold) {
        throw new DomainError('not-found', 'Match session not found.');
      }
      const resRef = db.collection('wallets').doc(uid).collection('transactions').doc(`res_${matchId}`);
      const refundRef = db.collection('wallets').doc(uid).collection('transactions').doc(`refund_${matchId}_${Date.now()}`);
      const walletRef = db.collection('wallets').doc(uid);
      const [resSnap, walletSnap] = await Promise.all([
        tx.get(resRef),
        tx.get(walletRef),
      ]);
      if (!resSnap.exists || !walletSnap.exists) {
        return { idempotentReplay: false, refundedUids: [], refundedAmount: 0 };
      }
      const resData = resSnap.data() || {};
      if (resData.status === 'RELEASED') {
        return { idempotentReplay: true, refundedUids: [uid], refundedAmount: 0 };
      }
      const wallet = normalizeWalletDoc(uid, walletSnap.data());
      const feeMatch = String(resData.description || '').match(/(\d+)/);
      const holdAmount = Math.min(
        wallet.reservedPoints,
        Math.trunc(resData.reservedAmount || (feeMatch ? parseInt(feeMatch[1], 10) : 0))
      );
      if (holdAmount > 0) {
        tx.update(walletRef, {
          availablePoints: wallet.availablePoints + holdAmount,
          reservedPoints: wallet.reservedPoints - holdAmount,
          walletMode: 'TEST',
          unit: PLATFORM_UNIT,
          mode: SANDBOX_MODE,
          isRealMoney: false,
          updatedAt: ts,
        });
      }
      tx.update(resRef, { status: 'RELEASED' });
      tx.set(refundRef, buildWalletTxDoc({
        txId: refundRef.id,
        uid,
        txRef: `REF-${matchId.slice(0, 12).toUpperCase()}`,
        typeName: 'REFUND',
        amount: 0,
        balanceBefore: wallet.currentPoints,
        balanceAfter: wallet.currentPoints,
        pointCategory: 'COMPETITION',
        description: `[CLUB POINTS] Released matchmaking queue hold (${holdAmount}): ${reason}`.slice(0, 240),
        status: 'COMPLETED',
        sourceAccount: `ESCROW_${matchId}`,
        destinationAccount: uid,
        idempotencyKey: refundRef.id,
        referenceId: matchId,
        ts,
      }));
      return { idempotentReplay: false, refundedUids: [uid], refundedAmount: holdAmount };
    }

    const match = matchSnap.data() || {};
    const participants = Array.isArray(match.participantUids) ? match.participantUids : [];
    if (!participants.includes(uid)) {
      throw new DomainError('permission-denied', 'Caller is not a participant in this match.');
    }
    if (match.status === 'COMPLETED' || match.settledMatchId === matchId) {
      throw new DomainError('failed-precondition', 'Completed matches cannot be refunded.');
    }

    return refundMatchParticipantsInTx(tx, db, { matchRef, matchId, match, reason, ts });
  });
}

async function handleAdminAssignRole({ db, auth, payload, serverTimestamp }) {
  const targetUid = sanitizeId(payload && payload.targetUid, 'targetUid');
  const nextRole = String((payload && payload.role) || 'NONE').trim().toUpperCase();
  if (!['ADMIN', 'MANAGER', 'MODERATOR', 'SUPPORT', 'NONE'].includes(nextRole)) {
    throw new DomainError('invalid-argument', 'Role must be ADMIN, MANAGER, MODERATOR, SUPPORT, or NONE.');
  }
  const permissions = Array.isArray(payload && payload.permissions)
    ? payload.permissions.map((p) => String(p)).slice(0, 32)
    : [];

  return db.runTransaction(async (tx) => {
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_SECURITY', { requireSuperAdmin: true });
    if (targetUid === actor.uid) {
      throw new DomainError('permission-denied', 'Cannot overwrite Primary Super Admin operator role.');
    }
    const pubRef = db.collection('users_public').doc(targetUid);
    const privRef = db.collection('users_private').doc(targetUid);
    const adminRef = db.collection('admins').doc(targetUid);
    const [pubSnap, privSnap, adminSnap] = await Promise.all([
      tx.get(pubRef),
      tx.get(privRef),
      tx.get(adminRef),
    ]);
    if (!pubSnap.exists) {
      throw new DomainError('not-found', 'Existing player account not found. Cannot create duplicate operator account.');
    }
    if (adminSnap.exists && adminSnap.data().isPrimarySuperAdmin === true) {
      throw new DomainError('permission-denied', 'Primary Super Admin is permanently protected.');
    }
    const ts = serverTimestamp();
    if (nextRole === 'NONE') {
      if (adminSnap.exists) {
        tx.update(adminRef, { active: false, role: 'MODERATOR', permissions: [], updatedAt: ts });
      }
      writeAuditLog(tx, db, {
        actorUserId: actor.uid,
        actorRole: actor.role,
        action: 'REVOKE_ADMIN_ROLE',
        targetType: 'USER',
        targetId: targetUid,
        details: `Revoked operator privileges for existing user ${targetUid}`,
        ts,
      });
      return { targetUid, role: 'NONE', active: false };
    }
    const pub = pubSnap.data() || {};
    const priv = privSnap.exists ? (privSnap.data() || {}) : {};
    const existingAdmin = adminSnap.exists ? (adminSnap.data() || {}) : {};
    const opDoc = {
      userId: targetUid,
      email: String(priv.email || existingAdmin.email || `${targetUid}@member.1v1club`),
      username: String(pub.username || existingAdmin.username || targetUid).slice(0, 40),
      displayName: String(pub.displayName || existingAdmin.displayName || pub.username || targetUid).slice(0, 80),
      role: nextRole,
      isPrimarySuperAdmin: false,
      active: true,
      permissions,
      createdAt: existingAdmin.createdAt || ts,
      updatedAt: ts,
    };
    tx.set(adminRef, opDoc);
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: `ASSIGN_ROLE_${nextRole}`,
      targetType: 'USER',
      targetId: targetUid,
      details: `Assigned ${nextRole} role to existing user ${opDoc.username} with ${permissions.length} permissions`,
      ts,
    });
    return { targetUid, role: nextRole, active: true, permissions };
  });
}

/**
 * Future Withdrawal Lifecycle Scaffolding.
 * Hard-blocked whenever config/platform_economy.withdrawalsEnabled !== true.
 * Lifecycle: PENDING -> UNDER_REVIEW -> APPROVED -> PROCESSING -> PAID | REJECTED | CANCELLED.
 */
async function handleRequestWithdrawal({ db, auth, payload, now, serverTimestamp }) {
  const uid = assertAuth(auth);
  const amount = parsePositiveInt(payload && payload.amount, 'amount', 10_000_000);
  const idempotencyKey = sanitizeId(payload && payload.idempotencyKey, 'idempotencyKey');
  const payoutMethod = String((payload && payload.payoutMethod) || 'SHAM_CASH').trim().toUpperCase();
  if (!['SHAM_CASH', 'BANK_TRANSFER'].includes(payoutMethod)) {
    throw new DomainError('invalid-argument', 'payoutMethod must be SHAM_CASH or BANK_TRANSFER.');
  }
  const destinationAccount = String((payload && payload.destinationAccount) || '').trim();
  if (destinationAccount.length < 6 || destinationAccount.length > 120) {
    throw new DomainError('invalid-argument', 'Valid destination account reference is required.');
  }

  const economyCfgRef = db.collection('config').doc('platform_economy');
  const idemRef = db.collection('idempotencyKeys').doc(`wd_req_${uid}_${idempotencyKey}`);
  const walletRef = db.collection('wallets').doc(uid);
  const reqId = `wd_${idempotencyKey}`;
  const wdRef = db.collection('withdrawal_requests').doc(reqId);

  return db.runTransaction(async (tx) => {
    const economySnap = await tx.get(economyCfgRef);
    const withdrawalsEnabled = economySnap.exists && economySnap.data() && economySnap.data().withdrawalsEnabled === true;
    const ts = serverTimestamp();

    if (!withdrawalsEnabled) {
      writeAuditLog(tx, db, {
        actorUserId: uid,
        actorRole: 'PLAYER',
        action: 'BLOCKED_WITHDRAWAL_DISABLED',
        targetType: 'WALLET',
        targetId: uid,
        details: `Blocked withdrawal request (${amount} via ${payoutMethod}) because withdrawalsEnabled=false`,
        ts,
      });
      throw new DomainError(
        'failed-precondition',
        'Withdrawals are disabled in Sandbox Points Mode until official activation.'
      );
    }

    const existingIdem = await tx.get(idemRef);
    if (existingIdem.exists) {
      return { idempotentReplay: true, ...(existingIdem.data().result || {}) };
    }
    const walletSnap = await tx.get(walletRef);
    if (!walletSnap.exists) {
      throw new DomainError('failed-precondition', 'Wallet not found.');
    }
    const wallet = normalizeWalletDoc(uid, walletSnap.data());
    if (wallet.availablePoints < amount) {
      throw new DomainError('failed-precondition', `Insufficient available balance (available=${wallet.availablePoints}, required=${amount}).`);
    }

    const nextReserved = wallet.reservedPoints + amount;
    const nextAvail = wallet.currentPoints - nextReserved;
    tx.update(walletRef, {
      availablePoints: nextAvail,
      reservedPoints: nextReserved,
      updatedAt: ts,
    });

    const requestDoc = {
      requestId: reqId,
      userId: uid,
      amount,
      payoutMethod,
      destinationAccount,
      status: 'PENDING',
      unit: PLATFORM_UNIT,
      history: [{ status: 'PENDING', actorUid: uid, atMs: now(), note: 'Submitted' }],
      createdAt: ts,
      updatedAt: ts,
    };
    tx.set(wdRef, requestDoc);
    tx.set(walletRef.collection('transactions').doc(`wd_res_${reqId}`), buildWalletTxDoc({
      txId: `wd_res_${reqId}`,
      uid,
      txRef: `WD-RES-${idempotencyKey.slice(0, 10).toUpperCase()}`,
      typeName: 'WITHDRAWAL_RESERVE',
      amount: 0,
      balanceBefore: wallet.currentPoints,
      balanceAfter: wallet.currentPoints,
      pointCategory: 'COMPETITION',
      description: `Reserved ${amount} points for withdrawal (${payoutMethod})`,
      status: 'PENDING',
      sourceAccount: uid,
      destinationAccount: `WITHDRAWAL_${reqId}`,
      idempotencyKey,
      referenceId: reqId,
      ts,
    }));
    writePlatformLedger(tx, db, {
      txId: `wd_res_${reqId}`,
      uid,
      type: 'WITHDRAWAL_RESERVE',
      points: amount,
      balanceBefore: wallet.currentPoints,
      balanceAfter: wallet.currentPoints,
      sourceAccount: uid,
      destinationAccount: `WITHDRAWAL_${reqId}`,
      status: 'PENDING',
      createdAt: ts,
      idempotencyKey,
      referenceId: reqId,
    });

    const result = { requestId: reqId, status: 'PENDING', amount, reservedAfter: nextReserved };
    tx.set(idemRef, { uid, action: 'requestWithdrawal', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
}

const VALID_WITHDRAWAL_TRANSITIONS = {
  PENDING: ['UNDER_REVIEW', 'REJECTED', 'CANCELLED'],
  UNDER_REVIEW: ['APPROVED', 'REJECTED', 'CANCELLED'],
  APPROVED: ['PROCESSING', 'REJECTED', 'CANCELLED'],
  PROCESSING: ['PAID', 'REJECTED'],
};

async function handleAdvanceWithdrawalLifecycle({ db, auth, payload, now, serverTimestamp }) {
  const requestId = sanitizeId(payload && payload.requestId, 'requestId');
  const nextStatus = String((payload && payload.nextStatus) || '').trim().toUpperCase();
  const note = String((payload && payload.note) || '').trim().slice(0, 200);
  const providerTransferRef = String((payload && payload.providerTransferRef) || '').trim();
  const providerVerified = Boolean(payload && payload.providerVerified === true);

  const economyCfgRef = db.collection('config').doc('platform_economy');
  const wdRef = db.collection('withdrawal_requests').doc(requestId);

  return db.runTransaction(async (tx) => {
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_WALLET_ECONOMY', { rejectSupport: true });
    const economySnap = await tx.get(economyCfgRef);
    const withdrawalsEnabled = economySnap.exists && economySnap.data() && economySnap.data().withdrawalsEnabled === true;
    if (!withdrawalsEnabled) {
      throw new DomainError(
        'failed-precondition',
        'Withdrawals lifecycle is disabled in Sandbox Points Mode.'
      );
    }

    const wdSnap = await tx.get(wdRef);
    if (!wdSnap.exists) {
      throw new DomainError('not-found', 'Withdrawal request not found.');
    }
    const wd = wdSnap.data() || {};
    const curStatus = String(wd.status || '').toUpperCase();
    const allowed = VALID_WITHDRAWAL_TRANSITIONS[curStatus] || [];
    if (!allowed.includes(nextStatus)) {
      throw new DomainError('failed-precondition', `Invalid withdrawal transition: ${curStatus} -> ${nextStatus}`);
    }

    if (nextStatus === 'PAID' && wd.payoutMethod === 'SHAM_CASH') {
      if (!providerVerified || providerTransferRef.length < 6) {
        throw new DomainError(
          'failed-precondition',
          'Sham Cash payout requires server-verified provider reference; receipt note/image alone is insufficient.'
        );
      }
    }

    const targetUid = sanitizeId(wd.userId, 'userId');
    const amount = parsePositiveInt(wd.amount, 'amount', 10_000_000);
    const walletRef = db.collection('wallets').doc(targetUid);
    const walletSnap = await tx.get(walletRef);
    if (!walletSnap.exists) {
      throw new DomainError('not-found', 'Target wallet not found.');
    }
    const wallet = normalizeWalletDoc(targetUid, walletSnap.data());
    const ts = serverTimestamp();

    if (nextStatus === 'PAID') {
      if (wallet.reservedPoints < amount || wallet.currentPoints < amount) {
        throw new DomainError('failed-precondition', 'Insufficient reserved funds to finalize payout.');
      }
      const nextCurrent = wallet.currentPoints - amount;
      const nextReserved = wallet.reservedPoints - amount;
      const nextAvail = nextCurrent - nextReserved;
      tx.update(walletRef, {
        currentPoints: nextCurrent,
        availablePoints: nextAvail,
        reservedPoints: nextReserved,
        totalSpent: wallet.totalSpent + amount,
        updatedAt: ts,
      });
      const txId = `wd_paid_${requestId}`;
      tx.set(walletRef.collection('transactions').doc(txId), buildWalletTxDoc({
        txId,
        uid: targetUid,
        txRef: `WD-PAID-${requestId.slice(0, 10).toUpperCase()}`,
        typeName: 'WITHDRAWAL_PAID',
        amount: -amount,
        balanceBefore: wallet.currentPoints,
        balanceAfter: nextCurrent,
        pointCategory: 'COMPETITION',
        description: `Withdrawal paid via ${wd.payoutMethod} (${providerTransferRef || 'verified'})`,
        status: 'COMPLETED',
        sourceAccount: targetUid,
        destinationAccount: `EXTERNAL_${wd.payoutMethod}`,
        idempotencyKey: txId,
        referenceId: requestId,
        ts,
      }));
      writePlatformLedger(tx, db, {
        txId,
        uid: targetUid,
        type: 'WITHDRAWAL_PAID',
        points: -amount,
        balanceBefore: wallet.currentPoints,
        balanceAfter: nextCurrent,
        sourceAccount: targetUid,
        destinationAccount: `EXTERNAL_${wd.payoutMethod}`,
        status: 'COMPLETED',
        createdAt: ts,
        idempotencyKey: txId,
        referenceId: requestId,
      });
    } else if (nextStatus === 'REJECTED' || nextStatus === 'CANCELLED') {
      const releaseAmt = Math.min(wallet.reservedPoints, amount);
      tx.update(walletRef, {
        availablePoints: wallet.availablePoints + releaseAmt,
        reservedPoints: wallet.reservedPoints - releaseAmt,
        updatedAt: ts,
      });
      const txId = `wd_rel_${requestId}`;
      tx.set(walletRef.collection('transactions').doc(txId), buildWalletTxDoc({
        txId,
        uid: targetUid,
        txRef: `WD-REL-${requestId.slice(0, 10).toUpperCase()}`,
        typeName: 'WITHDRAWAL_RELEASED',
        amount: 0,
        balanceBefore: wallet.currentPoints,
        balanceAfter: wallet.currentPoints,
        pointCategory: 'COMPETITION',
        description: `Withdrawal ${nextStatus.toLowerCase()} (${releaseAmt} released): ${note}`.slice(0, 240),
        status: 'COMPLETED',
        sourceAccount: `WITHDRAWAL_${requestId}`,
        destinationAccount: targetUid,
        idempotencyKey: txId,
        referenceId: requestId,
        ts,
      }));
      writePlatformLedger(tx, db, {
        txId,
        uid: targetUid,
        type: 'WITHDRAWAL_RELEASED',
        points: releaseAmt,
        balanceBefore: wallet.currentPoints,
        balanceAfter: wallet.currentPoints,
        sourceAccount: `WITHDRAWAL_${requestId}`,
        destinationAccount: targetUid,
        status: 'COMPLETED',
        createdAt: ts,
        idempotencyKey: txId,
        referenceId: requestId,
      });
    }

    const history = Array.isArray(wd.history) ? wd.history.slice() : [];
    history.push({ fromStatus: curStatus, toStatus: nextStatus, actorUid: actor.uid, atMs: now(), note });
    tx.update(wdRef, {
      status: nextStatus,
      reviewedBy: actor.uid,
      providerTransferRef: providerTransferRef || wd.providerTransferRef || null,
      history,
      updatedAt: ts,
    });
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: `WITHDRAWAL_${nextStatus}`,
      targetType: 'WALLET',
      targetId: targetUid,
      details: `req=${requestId} ${curStatus}->${nextStatus} amount=${amount} note=${note}`,
      ts,
    });
    return { requestId, previousStatus: curStatus, status: nextStatus };
  });
}

module.exports = {
  BOOTSTRAPPED_OWNER_EMAIL,
  DEFAULT_COMMISSION_PERCENT,
  DISPUTE_TIMEOUT_MS,
  PLATFORM_UNIT,
  SANDBOX_MODE,
  DomainError,
  calculateMatchPayout,
  calculateEloDelta,
  normalizeWalletDoc,
  handlePurchasePackage,
  handleSubmitShamCashVerification,
  handleAdminReviewShamCash,
  handleAdminAdjustWallet,
  handleReserveMatchEntry,
  handleSettleMatch,
  handleResolveMatchDispute,
  handleAdminSetAccountStatus,
  handleAttemptRealWithdrawal,
  handleRequestTestTopUp,
  handleAdminReviewTestTopUp,
  handleResolveTransferRecipient,
  handleInternalTestTransfer,
  handleCancelMatchAndRefund,
  handleAdminAssignRole,
  handleRequestWithdrawal,
  handleAdvanceWithdrawalLifecycle,
};
