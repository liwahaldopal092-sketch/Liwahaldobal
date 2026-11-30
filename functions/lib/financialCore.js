'use strict';

const BOOTSTRAPPED_OWNER_EMAIL = 'liwahaldopal092@gmail.com';
const DEFAULT_COMMISSION_PERCENT = 25;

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

async function assertAdminPermission(tx, db, auth, requiredPermission, { requireSuperAdmin = false } = {}) {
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
    throw new DomainError('failed-precondition', `${label} is not a TEST wallet.`);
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
      isRealMoney: false,
      updatedAt: ts,
    };
    if (!walletSnap.exists) {
      tx.set(walletRef, { userId: uid, ...nextWalletFields, createdAt: ts });
    } else {
      tx.update(walletRef, nextWalletFields);
    }

    const txRecord = {
      userId: uid,
      txRef: `TX-PUR-${idempotencyKey.slice(0, 12).toUpperCase()}`,
      typeName: 'VERIFIED_PACKAGE_PURCHASE',
      amount: totalGrant,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      feeAmount: 0,
      pointCategory: 'PURCHASED',
      description: `Verified ${provider} purchase (${packageId}: +${basePoints} SYP, +${bonusPoints} promo)`,
      status: 'COMPLETED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: ts,
    };
    tx.set(txRef, txRecord);

    const result = {
      txId: txDocId,
      txRef: txRecord.txRef,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      credited: totalGrant,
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
    const txDoc = {
      userId: uid,
      txRef: `SHAM-REQ-${idempotencyKey.slice(0, 10).toUpperCase()}`,
      typeName: 'SHAM_CASH_REQUEST',
      amount: amountPoints,
      balanceBefore: wallet.currentPoints,
      balanceAfter: wallet.currentPoints,
      feeAmount: 0,
      pointCategory: 'PURCHASED',
      description: `Sham Cash request: ${evidenceNote}`.slice(0, 240),
      status: 'PENDING_REVIEW',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: ts,
    };
    tx.set(txRef, txDoc);
    const result = { txId, txRef: txDoc.txRef, status: 'PENDING_REVIEW' };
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
  const decisionTxRef = walletRef.collection('transactions').doc(`sham_rev_${txId}`);

  return db.runTransaction(async (tx) => {
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_WALLET_ECONOMY');
    const reqSnap = await tx.get(reqRef);
    if (!reqSnap.exists) {
      throw new DomainError('not-found', 'Sham Cash verification request not found.');
    }
    const reqData = reqSnap.data() || {};
    if (reqData.typeName !== 'SHAM_CASH_REQUEST') {
      throw new DomainError('failed-precondition', 'Referenced transaction is not a Sham Cash request.');
    }
    const existingDecision = await tx.get(decisionTxRef);
    if (existingDecision.exists) {
      return { idempotentReplay: true, ...(existingDecision.data()) };
    }
    if (reqData.status !== 'PENDING_REVIEW') {
      throw new DomainError('failed-precondition', 'Sham Cash request has already been reviewed.');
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
        isRealMoney: false,
        updatedAt: ts,
      };
      if (!walletSnap.exists) {
        tx.set(walletRef, { userId: targetUid, ...nextWalletFields, createdAt: ts });
      } else {
        tx.update(walletRef, nextWalletFields);
      }
    }

    // Ledger append-only decision document (matches immutable transaction history design)
    const decisionDoc = {
      userId: targetUid,
      txRef: `SHAM-DEC-${txId.slice(0, 10).toUpperCase()}`,
      typeName: 'SHAM_CASH_DECISION',
      amount: creditAmount,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      feeAmount: 0,
      pointCategory: 'PURCHASED',
      description: `${approve ? 'Approved' : 'Rejected'} Sham Cash (${reqData.txRef})${reviewNote ? `: ${reviewNote}` : ''} by ${actor.uid}`.slice(0, 240),
      status: approve ? 'COMPLETED' : 'REJECTED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: ts,
    };
    tx.set(decisionTxRef, decisionDoc);
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: approve ? 'APPROVE_SHAM_CASH' : 'REJECT_SHAM_CASH',
      targetType: 'WALLET',
      targetId: targetUid,
      details: `${reqData.txRef} amount=${creditAmount} SYP (TEST) note=${reviewNote}`,
      ts,
      id: `aud_sham_${txId}`,
    });
    writeNotification(tx, db, {
      targetUserId: targetUid,
      category: 'WALLET_UPDATE',
      titleAr: approve ? 'تمت الموافقة على طلب الشحن التجريبي' : 'تم رفض طلب الشحن التجريبي',
      titleEn: approve ? 'TEST Verification Approved' : 'TEST Verification Rejected',
      bodyAr: approve ? `تم إضافة ${creditAmount} ل.س (تجريبي) إلى محفظتك.` : `تم رفض الطلب ${reqData.txRef}.`,
      bodyEn: approve ? `${creditAmount} SYP (TEST) credited to your wallet.` : `Request ${reqData.txRef} was rejected.`,
      referenceId: decisionTxRef.id,
      ts,
      id: `ntf_sham_${txId}`,
    });
    return {
      idempotentReplay: false,
      status: decisionDoc.status,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      credited: creditAmount,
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
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_WALLET_ECONOMY');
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
      isRealMoney: false,
      updatedAt: ts,
    };
    if (!walletSnap.exists) {
      tx.set(walletRef, { userId: targetUid, ...nextFields, createdAt: ts });
    } else {
      tx.update(walletRef, nextFields);
    }

    const txRecord = {
      userId: targetUid,
      txRef: `TX-ADM-${idempotencyKey.slice(0, 10).toUpperCase()}`,
      typeName: 'ADMIN_ADJUSTMENT',
      amount: delta,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      feeAmount: 0,
      pointCategory: category,
      description: `[TEST] ${reason} (by ${actor.uid})`.slice(0, 240),
      status: 'COMPLETED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: ts,
    };
    tx.set(txRef, txRecord);
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: delta > 0 ? 'ADMIN_TEST_CREDIT' : 'ADMIN_TEST_DEDUCT',
      targetType: 'WALLET',
      targetId: targetUid,
      details: `delta=${delta} SYP (TEST) category=${category} reason=${reason}`,
      ts,
      id: `aud_adm_${idempotencyKey}`,
    });
    writeNotification(tx, db, {
      targetUserId: targetUid,
      category: 'WALLET_UPDATE',
      titleAr: delta > 0 ? 'إضافة رصيد محفظة تجريبية' : 'خصم رصيد محفظة تجريبية',
      titleEn: delta > 0 ? 'TEST Wallet Credited' : 'TEST Wallet Deducted',
      bodyAr: `تعديل إداري بمقدار ${delta >= 0 ? `+${delta}` : delta} ل.س (تجريبي): ${reason}`,
      bodyEn: `Admin adjustment of ${delta >= 0 ? `+${delta}` : delta} SYP (TEST): ${reason}`,
      referenceId: txId,
      ts,
      id: `ntf_adm_${idempotencyKey}`,
    });

    const result = {
      txId,
      txRef: txRecord.txRef,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      delta,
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
      throw new DomainError('failed-precondition', `Insufficient SYP balance (available=${wallet.availablePoints}, required=${entryFee}).`);
    }
    const nextReserved = wallet.reservedPoints + entryFee;
    const nextAvail = wallet.currentPoints - nextReserved;
    const ts = serverTimestamp();

    tx.update(walletRef, {
      availablePoints: nextAvail,
      reservedPoints: nextReserved,
      walletMode: 'TEST',
      isRealMoney: false,
      updatedAt: ts,
    });
    tx.set(resTxRef, {
      userId: uid,
      txRef: txId,
      typeName: 'MATCH_ENTRY_RESERVE',
      amount: 0,
      balanceBefore: wallet.currentPoints,
      balanceAfter: wallet.currentPoints,
      feeAmount: 0,
      pointCategory: 'COMPETITION',
      description: `[TEST] Reserved ${entryFee} SYP for ${gameId}`,
      status: 'PENDING_REVIEW',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: ts,
    });
    return { idempotentReplay: false, reserved: entryFee, availableAfter: nextAvail };
  });
}

async function handleSettleMatch({ db, auth, payload, serverTimestamp }) {
  const uid = assertAuth(auth);
  const matchId = sanitizeId(payload && payload.matchId, 'matchId');
  const myScore = Math.max(0, Math.trunc((payload && payload.myScore) || 0));
  const opponentScore = Math.max(0, Math.trunc((payload && payload.opponentScore) || 0));

  const matchRef = db.collection('match_sessions').doc(matchId);
  const walletRef = db.collection('wallets').doc(uid);
  const payoutTxId = `payout_${matchId}`;
  const payoutTxRef = walletRef.collection('transactions').doc(payoutTxId);

  return db.runTransaction(async (tx) => {
    const matchSnap = await tx.get(matchRef);
    if (!matchSnap.exists) {
      throw new DomainError('not-found', 'Match session not found.');
    }
    const match = matchSnap.data();
    const participants = Array.isArray(match.participantUids) ? match.participantUids : [];
    if (!participants.includes(uid)) {
      throw new DomainError('permission-denied', 'Caller is not a participant in this match.');
    }
    if (match.status === 'CANCELLED') {
      throw new DomainError('failed-precondition', 'Match session was cancelled.');
    }

    const existingPayout = await tx.get(payoutTxRef);
    if (existingPayout.exists) {
      return { idempotentReplay: true, settled: true, winnerUid: match.winnerUid || '' };
    }

    const isHost = match.hostUid === uid;
    const opponentUid = isHost ? match.guestUid : match.hostUid;
    const myPubRef = db.collection('users_public').doc(uid);
    const oppPubRef = db.collection('users_public').doc(opponentUid);
    const resMatchRef = walletRef.collection('transactions').doc(`res_${matchId}`);
    const queueHoldDocId = match.gameId ? `res_q_${String(match.gameId).replace(/[^a-zA-Z0-9_-]/g, '_')}_${uid}` : '';
    const resQueueRef = queueHoldDocId ? walletRef.collection('transactions').doc(queueHoldDocId) : null;
    const [walletSnap, myPubSnap, oppPubSnap, resMatchSnap, resQueueSnap] = await Promise.all([
      tx.get(walletRef),
      tx.get(myPubRef),
      tx.get(oppPubRef),
      tx.get(resMatchRef),
      resQueueRef ? tx.get(resQueueRef) : Promise.resolve({ exists: false }),
    ]);

    const hostScoreFinal = match.status === 'COMPLETED'
      ? Math.max(0, Math.trunc(match.hostScore || 0))
      : (isHost ? myScore : opponentScore);
    const guestScoreFinal = match.status === 'COMPLETED'
      ? Math.max(0, Math.trunc(match.guestScore || 0))
      : (isHost ? opponentScore : myScore);
    const winnerUidFinal = match.status === 'COMPLETED'
      ? String(match.winnerUid || '')
      : (hostScoreFinal > guestScoreFinal
        ? match.hostUid
        : guestScoreFinal > hostScoreFinal
          ? match.guestUid
          : '');

    const ts = serverTimestamp();
    if (match.status !== 'COMPLETED') {
      tx.update(matchRef, {
        hostScore: hostScoreFinal,
        guestScore: guestScoreFinal,
        hostSubmitted: isHost || Boolean(match.hostSubmitted),
        guestSubmitted: !isHost || Boolean(match.guestSubmitted),
        winnerUid: winnerUidFinal,
        status: 'COMPLETED',
        stateSeq: Math.max(0, Math.trunc(match.stateSeq || 0)) + 1,
        updatedAt: ts,
      });
    } else {
      tx.update(matchRef, {
        hostSubmitted: isHost || Boolean(match.hostSubmitted),
        guestSubmitted: !isHost || Boolean(match.guestSubmitted),
        updatedAt: ts,
      });
    }

    const entryFee = Math.max(0, Math.trunc(match.entryFeePerPlayer || 0));
    const isPaid = match.mode !== 'PRACTICE' && entryFee > 0;
    const { platformFee, winnerReward } = calculateMatchPayout(entryFee, DEFAULT_COMMISSION_PERCENT);
    const won = winnerUidFinal === uid;
    const draw = winnerUidFinal === '';

    const wallet = normalizeWalletDoc(uid, walletSnap.exists ? walletSnap.data() : null);
    const released = isPaid ? Math.min(wallet.reservedPoints, entryFee) : 0;
    const nextReserved = Math.max(0, wallet.reservedPoints - released);
    const netDelta = !isPaid ? 0 : won ? (winnerReward - entryFee) : draw ? 0 : -entryFee;
    const nextCurrent = Math.max(nextReserved, Math.max(0, wallet.currentPoints + netDelta));
    const nextAvail = Math.max(0, nextCurrent - nextReserved);

    if (isPaid) {
      tx.update(walletRef, {
        currentPoints: nextCurrent,
        availablePoints: nextAvail,
        reservedPoints: nextReserved,
        totalEarned: wallet.totalEarned + (won ? winnerReward : 0),
        totalSpent: wallet.totalSpent + entryFee,
        competitionPoints: Math.max(0, wallet.competitionPoints + netDelta),
        walletMode: 'TEST',
        isRealMoney: false,
        updatedAt: ts,
      });
      if (resMatchSnap.exists && resMatchSnap.data() && resMatchSnap.data().status !== 'RELEASED') {
        tx.update(resMatchRef, { status: 'RELEASED' });
      } else if (resQueueRef && resQueueSnap.exists && resQueueSnap.data() && resQueueSnap.data().status !== 'RELEASED') {
        tx.update(resQueueRef, { status: 'RELEASED' });
      }
    }

    tx.set(payoutTxRef, {
      userId: uid,
      txRef: payoutTxId,
      typeName: won ? 'MATCH_REWARD_PAYOUT' : 'MATCH_ENTRY_RESERVE',
      amount: netDelta,
      balanceBefore: wallet.currentPoints,
      balanceAfter: nextCurrent,
      feeAmount: isPaid && !draw ? platformFee : 0,
      pointCategory: 'COMPETITION',
      description: won
        ? `[TEST] ${match.gameId} win (+${winnerReward} SYP | 25% fee ${platformFee})`
        : draw
          ? `[TEST] ${match.gameId} draw`
          : `[TEST] ${match.gameId} match (-${entryFee} SYP)`,
      status: 'COMPLETED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: ts,
    });

    if (isPaid) {
      writeNotification(tx, db, {
        targetUserId: uid,
        category: 'MATCH_SETTLEMENT',
        titleAr: won ? 'فوز في مباراة مصنّفة (تجريبي)' : draw ? 'تعادل في مباراة مصنّفة' : 'نتيجة مباراة مصنّفة',
        titleEn: won ? 'Ranked TEST Match Victory' : draw ? 'Ranked TEST Match Draw' : 'Ranked TEST Match Settled',
        bodyAr: won ? `ربحت ${winnerReward} ل.س (تجريبي) بعد عمولة المنصة.` : draw ? 'تم فك حجز رسوم الدخول بالكامل.' : `تم تسوية رسوم الدخول (${entryFee} ل.س تجريبي).`,
        bodyEn: won ? `You won ${winnerReward} SYP (TEST) after 25% platform fee.` : draw ? 'Your entry fee hold was released.' : `Match settled (${entryFee} SYP TEST entry).`,
        referenceId: matchId,
        ts,
        id: `ntf_settle_${matchId}_${uid}`,
      });
    }

    let nextElo = null;
    if (myPubSnap.exists) {
      const myPub = myPubSnap.data();
      const oppPub = oppPubSnap.exists ? oppPubSnap.data() : null;
      const curXp = Math.max(0, Math.trunc(myPub.xp || 0));
      const curElo = Math.trunc(myPub.eloRating || 1200);
      const oppElo = Math.trunc((oppPub && oppPub.eloRating) || 1200);
      const xpGain = won ? 120 : draw ? 65 : 40;
      const nextXp = curXp + xpGain;
      const nextLevel = Math.min(200, Math.max(1, 1 + Math.floor(nextXp / 250)));
      const eloDelta = match.mode === 'RANKED'
        ? calculateEloDelta(curElo, oppElo, won ? 1.0 : draw ? 0.5 : 0.0)
        : 0;
      nextElo = Math.min(5000, Math.max(100, curElo + eloDelta));
      tx.update(myPubRef, {
        level: nextLevel,
        xp: nextXp,
        eloRating: nextElo,
        wins: Math.max(0, Math.trunc(myPub.wins || 0)) + (won ? 1 : 0),
        losses: Math.max(0, Math.trunc(myPub.losses || 0)) + (!won && !draw ? 1 : 0),
        winStreak: won ? Math.max(0, Math.trunc(myPub.winStreak || 0)) + 1 : draw ? Math.max(0, Math.trunc(myPub.winStreak || 0)) : 0,
        updatedAt: ts,
      });
    }

    return {
      idempotentReplay: false,
      settled: true,
      winnerUid: winnerUidFinal,
      netDelta,
      balanceAfter: nextCurrent,
      nextElo,
    };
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
      details: `Blocked real-money withdrawal attempt (amount=${amount}) in Live Testing Mode`,
      ts,
    });
  });
  throw new DomainError('permission-denied', 'Real-money withdrawals are permanently disabled during Live Testing Mode.');
}

async function handleRequestTestTopUp({ db, auth, payload, now, serverTimestamp }) {
  const uid = assertAuth(auth);
  const amount = parsePositiveInt(payload && payload.amount, 'amount', 10_000_000);
  const idempotencyKey = sanitizeId(payload && payload.idempotencyKey, 'idempotencyKey');
  const note = String((payload && payload.note) || 'Simulated TEST top-up request').trim().slice(0, 240);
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
      note: note || 'Simulated TEST top-up request',
      status: 'PENDING_REVIEW',
      walletMode: 'TEST',
      isRealMoney: false,
      reviewedBy: null,
      reviewNote: null,
      createdAt: ts,
      updatedAt: ts,
      reviewedAt: null,
    };
    tx.set(reqRef, docData);
    const result = { requestId: reqId, status: 'PENDING_REVIEW', amount, walletMode: 'TEST' };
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
    const actor = await assertAdminPermission(tx, db, auth, 'MANAGE_WALLET_ECONOMY');
    const existingIdem = await tx.get(idemRef);
    if (existingIdem.exists) {
      return { idempotentReplay: true, ...(existingIdem.data().result || {}) };
    }
    const reqSnap = await tx.get(reqRef);
    if (!reqSnap.exists) {
      throw new DomainError('not-found', 'Simulated test top-up request not found.');
    }
    const reqData = reqSnap.data() || {};
    assertTestWalletEligible(reqData, 'TopUpRequest');
    if (reqData.status !== 'PENDING_REVIEW') {
      throw new DomainError('failed-precondition', 'Top-up request has already been reviewed.');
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
        isRealMoney: false,
        updatedAt: ts,
      };
      if (!walletSnap.exists) {
        tx.set(walletRef, { userId: targetUid, ...nextWalletFields, createdAt: ts });
      } else {
        tx.update(walletRef, nextWalletFields);
      }
      const txDocRef = walletRef.collection('transactions').doc(`topup_tx_${requestId}`);
      tx.set(txDocRef, {
        userId: targetUid,
        txRef: `TEST-TOPUP-${requestId.slice(0, 10).toUpperCase()}`,
        typeName: 'TEST_TOPUP_REQUEST',
        amount: creditAmount,
        balanceBefore: wallet.currentPoints,
        balanceAfter: nextCurrent,
        feeAmount: 0,
        pointCategory: 'PROMO',
        description: `[TEST] Approved simulated top-up (${reqData.note})${reviewNote ? ` • ${reviewNote}` : ''}`.slice(0, 240),
        status: 'COMPLETED',
        walletMode: 'TEST',
        isRealMoney: false,
        createdAt: ts,
      });
    }

    const nextReqStatus = approve ? 'APPROVED' : 'REJECTED';
    tx.update(reqRef, {
      status: nextReqStatus,
      reviewedBy: actor.uid,
      reviewNote: reviewNote || (approve ? 'Approved TEST credit' : 'Rejected by Finance Admin'),
      reviewedAt: ts,
      updatedAt: ts,
    });
    writeAuditLog(tx, db, {
      actorUserId: actor.uid,
      actorRole: actor.role,
      action: approve ? 'APPROVE_TEST_TOPUP' : 'REJECT_TEST_TOPUP',
      targetType: 'WALLET',
      targetId: targetUid,
      details: `req=${requestId} amount=${reqData.amount} SYP (TEST) status=${nextReqStatus}`,
      ts,
      id: `aud_topup_${requestId}`,
    });
    writeNotification(tx, db, {
      targetUserId: targetUid,
      category: 'WALLET_UPDATE',
      titleAr: approve ? 'اعتماد شحن المحفظة التجريبية' : 'رفض طلب الشحن التجريبي',
      titleEn: approve ? 'Simulated TEST Top-Up Approved' : 'Simulated TEST Top-Up Rejected',
      bodyAr: approve ? `تمت إضافة ${creditAmount} ل.س (تجريبي) إلى محفظتك.` : `تم رفض طلب الشحن التجريبي بقيمة ${reqData.amount} ل.س.`,
      bodyEn: approve ? `${creditAmount} SYP (TEST) was credited to your wallet.` : `Your simulated top-up request of ${reqData.amount} SYP (TEST) was rejected.`,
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
    };
    tx.set(idemRef, { uid: actor.uid, action: 'adminReviewTestTopUp', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
}

async function handleInternalTestTransfer({ db, auth, payload, now, serverTimestamp }) {
  const fromUid = assertAuth(auth);
  const toUid = sanitizeId(payload && payload.toUid, 'toUid');
  if (fromUid === toUid) {
    throw new DomainError('invalid-argument', 'Self-transfer is not allowed.');
  }
  if (toUid === '1v1_official_support') {
    throw new DomainError('invalid-argument', 'Official support system account cannot receive transfers.');
  }
  const amount = parsePositiveInt(payload && payload.amount, 'amount', 10_000_000);
  const idempotencyKey = sanitizeId(payload && payload.idempotencyKey, 'idempotencyKey');
  const note = String((payload && payload.note) || 'Internal TEST transfer').trim().slice(0, 160);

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
    if (senderPrivSnap.exists && senderPrivSnap.data().accountStatus && senderPrivSnap.data().accountStatus !== 'ACTIVE') {
      throw new DomainError('permission-denied', 'Sender account is not active.');
    }
    if (receiverPrivSnap.exists && receiverPrivSnap.data().accountStatus && receiverPrivSnap.data().accountStatus !== 'ACTIVE') {
      throw new DomainError('failed-precondition', 'Recipient account is suspended or inactive.');
    }
    if (!senderWalletSnap.exists) {
      throw new DomainError('failed-precondition', 'Sender TEST wallet not found.');
    }
    const senderWallet = normalizeWalletDoc(fromUid, senderWalletSnap.data());
    const receiverWallet = normalizeWalletDoc(toUid, receiverWalletSnap.exists ? receiverWalletSnap.data() : null);

    if (senderWallet.availablePoints < amount) {
      throw new DomainError('failed-precondition', `Insufficient unlocked TEST balance (available=${senderWallet.availablePoints}, required=${amount}).`);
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
      isRealMoney: false,
      updatedAt: ts,
    });

    const receiverFields = {
      currentPoints: receiverNextCurrent,
      availablePoints: receiverNextAvail,
      reservedPoints: receiverWallet.reservedPoints,
      totalEarned: receiverWallet.totalEarned + amount,
      totalSpent: receiverWallet.totalSpent,
      purchasedPoints: receiverWallet.purchasedPoints,
      promoPoints: receiverWallet.promoPoints + amount,
      competitionPoints: receiverWallet.competitionPoints,
      walletMode: 'TEST',
      isRealMoney: false,
      updatedAt: ts,
    };
    if (!receiverWalletSnap.exists) {
      tx.set(receiverWalletRef, { userId: toUid, ...receiverFields, createdAt: ts });
    } else {
      tx.update(receiverWalletRef, receiverFields);
    }

    const receiverName = (receiverPubSnap.data() && receiverPubSnap.data().username) || toUid;
    const txOutId = `xfer_out_${idempotencyKey}`;
    const txInId = `xfer_in_${idempotencyKey}`;
    const txRefCode = `TX-XFER-${idempotencyKey.slice(0, 10).toUpperCase()}`;

    tx.set(senderWalletRef.collection('transactions').doc(txOutId), {
      userId: fromUid,
      txRef: txRefCode,
      typeName: 'INTERNAL_TEST_TRANSFER_OUT',
      amount: -amount,
      balanceBefore: senderWallet.currentPoints,
      balanceAfter: senderNextCurrent,
      feeAmount: 0,
      pointCategory: 'PROMO',
      description: `[TEST] Internal transfer to ${receiverName}: ${note}`.slice(0, 240),
      status: 'COMPLETED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: ts,
    });
    tx.set(receiverWalletRef.collection('transactions').doc(txInId), {
      userId: toUid,
      txRef: txRefCode,
      typeName: 'INTERNAL_TEST_TRANSFER_IN',
      amount,
      balanceBefore: receiverWallet.currentPoints,
      balanceAfter: receiverNextCurrent,
      feeAmount: 0,
      pointCategory: 'PROMO',
      description: `[TEST] Internal transfer from ${fromUid}: ${note}`.slice(0, 240),
      status: 'COMPLETED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: ts,
    });

    writeNotification(tx, db, {
      targetUserId: toUid,
      category: 'WALLET_UPDATE',
      titleAr: 'استلام تحويل تجريبي داخلي',
      titleEn: 'Internal TEST Transfer Received',
      bodyAr: `استلمت ${amount} ل.س (تجريبي) (${note}).`,
      bodyEn: `You received ${amount} SYP (TEST) (${note}).`,
      referenceId: txInId,
      ts,
      id: `ntf_xfer_${idempotencyKey}`,
    });

    const result = {
      txRef: txRefCode,
      fromUid,
      toUid,
      amount,
      senderBalanceAfter: senderNextCurrent,
      receiverBalanceAfter: receiverNextCurrent,
    };
    tx.set(idemRef, { uid: fromUid, action: 'internalTestTransfer', createdAtMs: now(), result });
    return { idempotentReplay: false, ...result };
  });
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
      // Queue ticket hold belongs exclusively to caller UID inside `res_${matchId}` under caller's wallet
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
      const holdAmount = Math.min(wallet.reservedPoints, feeMatch ? parseInt(feeMatch[1], 10) : 0);
      if (holdAmount > 0) {
        tx.update(walletRef, {
          availablePoints: wallet.availablePoints + holdAmount,
          reservedPoints: wallet.reservedPoints - holdAmount,
          walletMode: 'TEST',
          isRealMoney: false,
          updatedAt: ts,
        });
      }
      tx.update(resRef, { status: 'RELEASED' });
      tx.set(refundRef, {
        userId: uid,
        txRef: `REF-${matchId.slice(0, 12).toUpperCase()}`,
        typeName: 'REFUND',
        amount: 0,
        balanceBefore: wallet.currentPoints,
        balanceAfter: wallet.currentPoints,
        feeAmount: 0,
        pointCategory: 'COMPETITION',
        description: `[TEST] Released matchmaking queue hold (${holdAmount} SYP): ${reason}`.slice(0, 240),
        status: 'COMPLETED',
        walletMode: 'TEST',
        isRealMoney: false,
        createdAt: ts,
      });
      return { idempotentReplay: false, refundedUids: [uid], refundedAmount: holdAmount };
    }

    const match = matchSnap.data() || {};
    const participants = Array.isArray(match.participantUids) ? match.participantUids : [];
    if (!participants.includes(uid)) {
      throw new DomainError('permission-denied', 'Caller is not a participant in this match.');
    }
    if (match.status === 'COMPLETED') {
      throw new DomainError('failed-precondition', 'Completed matches cannot be refunded.');
    }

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
      const hasMatchRes = p.resSnap.exists && p.resSnap.data() && p.resSnap.data().status !== 'RELEASED';
      const hasQueueRes = p.resQueueSnap.exists && p.resQueueSnap.data() && p.resQueueSnap.data().status !== 'RELEASED';
      if ((!hasMatchRes && !hasQueueRes) || p.paySnap.exists || !p.wSnap.exists || entryFee <= 0) {
        continue;
      }
      const wallet = normalizeWalletDoc(p.pUid, p.wSnap.data());
      const releaseAmt = Math.min(wallet.reservedPoints, entryFee);
      tx.update(p.wRef, {
        availablePoints: wallet.availablePoints + releaseAmt,
        reservedPoints: wallet.reservedPoints - releaseAmt,
        walletMode: 'TEST',
        isRealMoney: false,
        updatedAt: ts,
      });
      if (hasMatchRes) {
        tx.update(p.resRef, { status: 'RELEASED' });
      } else if (hasQueueRes && p.resQueueRef) {
        tx.update(p.resQueueRef, { status: 'RELEASED' });
      }
      tx.set(p.refRef, {
        userId: p.pUid,
        txRef: `REF-${matchId.slice(0, 12).toUpperCase()}`,
        typeName: 'REFUND',
        amount: 0,
        balanceBefore: wallet.currentPoints,
        balanceAfter: wallet.currentPoints,
        feeAmount: 0,
        pointCategory: 'COMPETITION',
        description: `[TEST] Match cancelled refund (${releaseAmt} SYP released): ${reason}`.slice(0, 240),
        status: 'COMPLETED',
        walletMode: 'TEST',
        isRealMoney: false,
        createdAt: ts,
      });
      writeNotification(tx, db, {
        targetUserId: p.pUid,
        category: 'WALLET_UPDATE',
        titleAr: 'إرجاع رصيد مباراة ملغاة',
        titleEn: 'Match Hold Refunded',
        bodyAr: `تم فك حجز ${releaseAmt} ل.س (تجريبي) بعد إلغاء المباراة.`,
        bodyEn: `${releaseAmt} SYP (TEST) reservation was released after match cancellation.`,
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

module.exports = {
  BOOTSTRAPPED_OWNER_EMAIL,
  DEFAULT_COMMISSION_PERCENT,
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
  handleAdminSetAccountStatus,
  handleAttemptRealWithdrawal,
  handleRequestTestTopUp,
  handleAdminReviewTestTopUp,
  handleInternalTestTransfer,
  handleCancelMatchAndRefund,
  handleAdminAssignRole,
};
