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

function normalizeWalletDoc(uid, data) {
  const d = data || {};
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
      createdAt: ts,
    };
    tx.set(decisionTxRef, decisionDoc);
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
      description: `${reason} (by ${actor.uid})`.slice(0, 240),
      status: 'COMPLETED',
      createdAt: ts,
    };
    tx.set(txRef, txRecord);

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
    if (existing.exists) {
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
      description: `Reserved ${entryFee} SYP for ${gameId}`,
      status: 'PENDING_REVIEW',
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
    const [walletSnap, myPubSnap, oppPubSnap] = await Promise.all([
      tx.get(walletRef),
      tx.get(myPubRef),
      tx.get(oppPubRef),
    ]);

    const hostScoreFinal = isHost ? myScore : opponentScore;
    const guestScoreFinal = isHost ? opponentScore : myScore;
    const winnerUidFinal = hostScoreFinal > guestScoreFinal
      ? match.hostUid
      : guestScoreFinal > hostScoreFinal
        ? match.guestUid
        : '';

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
        updatedAt: ts,
      });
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
        ? `${match.gameId} win (+${winnerReward} | 25% fee ${platformFee})`
        : draw
          ? `${match.gameId} draw`
          : `${match.gameId} match (-${entryFee})`,
      status: 'COMPLETED',
      createdAt: ts,
    });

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
    tx.update(privRef, {
      accountStatus: nextStatus,
      updatedAt: serverTimestamp(),
    });
    return { targetUid, accountStatus: nextStatus };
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
};
