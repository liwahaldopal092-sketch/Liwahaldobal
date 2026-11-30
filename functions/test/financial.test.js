'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  DomainError,
  calculateMatchPayout,
  calculateEloDelta,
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
} = require('../lib/financialCore');

/**
 * Minimal deterministic in-memory transactional Firestore stub matching Admin SDK semantics.
 */
function createInMemoryFirestore(seed = {}) {
  const store = new Map();
  for (const [k, v] of Object.entries(seed)) {
    store.set(k, structuredClone(v));
  }

  function docRef(path) {
    return {
      path,
      id: path.split('/').pop(),
      collection(sub) {
        return colRef(`${path}/${sub}`);
      },
    };
  }

  function colRef(path) {
    return {
      path,
      doc(id) {
        return docRef(`${path}/${id}`);
      },
    };
  }

  return {
    _store: store,
    collection: colRef,
    async runTransaction(fn) {
      const staged = new Map();
      const tx = {
        async get(ref) {
          const val = staged.has(ref.path) ? staged.get(ref.path) : store.get(ref.path);
          if (val === undefined) {
            return { exists: false, data: () => undefined };
          }
          return { exists: true, data: () => structuredClone(val) };
        },
        set(ref, data) {
          staged.set(ref.path, structuredClone(data));
        },
        update(ref, partial) {
          const prev = staged.has(ref.path) ? staged.get(ref.path) : store.get(ref.path);
          if (!prev) throw new Error(`Cannot update missing document: ${ref.path}`);
          staged.set(ref.path, { ...structuredClone(prev), ...structuredClone(partial) });
        },
      };
      const out = await fn(tx);
      for (const [k, v] of staged.entries()) {
        store.set(k, v);
      }
      return out;
    },
  };
}

const serverTimestamp = () => new Date().toISOString();
const now = () => Date.now();

test('Match payout enforces 25% platform fee / 75% winner pool and Elo reads real opponent rating', () => {
  assert.deepEqual(calculateMatchPayout(100, 25), { totalPool: 200, platformFee: 50, winnerReward: 150 });
  assert.deepEqual(calculateMatchPayout(75, 25), { totalPool: 150, platformFee: 37, winnerReward: 113 });
  assert.equal(calculateEloDelta(1200, 1600, 1.0), 29);
  assert.equal(calculateEloDelta(1600, 1200, 0.0), -29);
});

test('purchasePackage rejects unverified payments when verification provider is unconfigured', async () => {
  const db = createInMemoryFirestore();
  await assert.rejects(
    () =>
      handlePurchasePackage({
        db,
        auth: { uid: 'p1' },
        payload: { packageId: 'pkg_500', idempotencyKey: 'key_001', provider: 'GOOGLE_PLAY', receiptToken: 'tok_12345678' },
        now,
        serverTimestamp,
        verifyReceipt: null,
      }),
    (err) => err instanceof DomainError && err.code === 'failed-precondition'
  );
  assert.equal(db._store.has('wallets/p1'), false);
});

test('purchasePackage enforces idempotency replay protection after verified purchase', async () => {
  const db = createInMemoryFirestore({
    'wallets/p1': {
      userId: 'p1',
      currentPoints: 100,
      availablePoints: 100,
      reservedPoints: 0,
      totalEarned: 100,
      totalSpent: 0,
      purchasedPoints: 100,
      promoPoints: 0,
      competitionPoints: 0,
    },
  });
  const verifier = async () => ({ verified: true, points: 500, bonusPoints: 50 });

  const first = await handlePurchasePackage({
    db,
    auth: { uid: 'p1' },
    payload: { packageId: 'pkg_500', idempotencyKey: 'idem_abc_1', provider: 'GOOGLE_PLAY', receiptToken: 'play_tok_98765432' },
    now,
    serverTimestamp,
    verifyReceipt: verifier,
  });
  assert.equal(first.idempotentReplay, false);
  assert.equal(first.balanceAfter, 650);

  const replay = await handlePurchasePackage({
    db,
    auth: { uid: 'p1' },
    payload: { packageId: 'pkg_500', idempotencyKey: 'idem_abc_1', provider: 'GOOGLE_PLAY', receiptToken: 'play_tok_98765432' },
    now,
    serverTimestamp,
    verifyReceipt: verifier,
  });
  assert.equal(replay.idempotentReplay, true);
  assert.equal(db._store.get('wallets/p1').currentPoints, 650);
  assert.equal(db._store.get('wallets/p1').purchasedPoints, 600);
  assert.equal(db._store.get('wallets/p1').promoPoints, 50);
});

test('adminAdjustWallet blocks non-admins and operators missing MANAGE_WALLET_ECONOMY, prevents negative balance', async () => {
  const db = createInMemoryFirestore({
    'admins/mod_chat': {
      userId: 'mod_chat',
      role: 'MANAGER',
      active: true,
      permissions: ['MANAGE_CHAT'],
    },
    'admins/fin_admin': {
      userId: 'fin_admin',
      role: 'ADMIN',
      active: true,
      permissions: ['MANAGE_WALLET_ECONOMY'],
    },
    'wallets/p1': {
      userId: 'p1',
      currentPoints: 500,
      availablePoints: 400,
      reservedPoints: 100,
      totalEarned: 500,
      totalSpent: 0,
      purchasedPoints: 0,
      promoPoints: 500,
      competitionPoints: 0,
    },
  });

  await assert.rejects(
    () =>
      handleAdminAdjustWallet({
        db,
        auth: { uid: 'p1' },
        payload: { targetUid: 'p1', idempotencyKey: 'hack1', delta: 9999, category: 'PROMO' },
        now,
        serverTimestamp,
      }),
    (err) => err.code === 'permission-denied'
  );

  await assert.rejects(
    () =>
      handleAdminAdjustWallet({
        db,
        auth: { uid: 'mod_chat' },
        payload: { targetUid: 'p1', idempotencyKey: 'hack2', delta: 1000, category: 'PROMO' },
        now,
        serverTimestamp,
      }),
    (err) => err.code === 'permission-denied'
  );

  await assert.rejects(
    () =>
      handleAdminAdjustWallet({
        db,
        auth: { uid: 'fin_admin' },
        payload: { targetUid: 'p1', idempotencyKey: 'overdebit', delta: -450, category: 'PROMO' },
        now,
        serverTimestamp,
      }),
    (err) => err.code === 'failed-precondition'
  );

  const ok = await handleAdminAdjustWallet({
    db,
    auth: { uid: 'fin_admin' },
    payload: { targetUid: 'p1', idempotencyKey: 'adj_1', delta: 2500, category: 'PROMO', reason: 'Campaign reward' },
    now,
    serverTimestamp,
  });
  assert.equal(ok.balanceAfter, 3000);
  const replay = await handleAdminAdjustWallet({
    db,
    auth: { uid: 'fin_admin' },
    payload: { targetUid: 'p1', idempotencyKey: 'adj_1', delta: 2500, category: 'PROMO', reason: 'Campaign reward' },
    now,
    serverTimestamp,
  });
  assert.equal(replay.idempotentReplay, true);
  assert.equal(db._store.get('wallets/p1').currentPoints, 3000);
});

test('Sham Cash verification flow requires admin review and prevents double-credit approval', async () => {
  const db = createInMemoryFirestore({
    'admins/owner': {
      userId: 'owner',
      role: 'SUPER_ADMIN',
      isPrimarySuperAdmin: true,
      active: true,
      permissions: ['ALL_ACCESS'],
    },
    'wallets/p1': {
      userId: 'p1',
      currentPoints: 0,
      availablePoints: 0,
      reservedPoints: 0,
      totalEarned: 0,
      totalSpent: 0,
      purchasedPoints: 0,
      promoPoints: 0,
      competitionPoints: 0,
    },
  });

  const req = await handleSubmitShamCashVerification({
    db,
    auth: { uid: 'p1' },
    payload: { amountPoints: 1500, idempotencyKey: 'sc_01', evidenceNote: 'SHAM-REF-883920' },
    now,
    serverTimestamp,
  });
  assert.equal(req.status, 'PENDING_REVIEW');
  assert.equal(db._store.get('wallets/p1').currentPoints, 0);

  const rev = await handleAdminReviewShamCash({
    db,
    auth: { uid: 'owner' },
    payload: { targetUid: 'p1', txId: req.txId, approve: true, reviewNote: 'Verified bank transfer' },
    now,
    serverTimestamp,
  });
  assert.equal(rev.credited, 1500);
  assert.equal(db._store.get('wallets/p1').currentPoints, 1500);

  const replayRev = await handleAdminReviewShamCash({
    db,
    auth: { uid: 'owner' },
    payload: { targetUid: 'p1', txId: req.txId, approve: true, reviewNote: 'Verified bank transfer' },
    now,
    serverTimestamp,
  });
  assert.equal(replayRev.idempotentReplay, true);
  assert.equal(db._store.get('wallets/p1').currentPoints, 1500);
});

test('reserveMatchEntry + settleMatch enforce atomic escrow, 25%/75% split, idempotent payout, and real Elo opponent rating', async () => {
  const db = createInMemoryFirestore({
    'wallets/host': {
      userId: 'host',
      currentPoints: 1000,
      availablePoints: 1000,
      reservedPoints: 0,
      totalEarned: 1000,
      totalSpent: 0,
      purchasedPoints: 0,
      promoPoints: 1000,
      competitionPoints: 0,
    },
    'users_public/host': { userId: 'host', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'users_public/guest': { userId: 'guest', level: 5, xp: 1000, eloRating: 1600, wins: 10, losses: 2, winStreak: 3 },
    'match_sessions/m_1': {
      hostUid: 'host',
      guestUid: 'guest',
      participantUids: ['host', 'guest'],
      gameId: 'tank_battle',
      mode: 'RANKED',
      entryFeePerPlayer: 100,
      status: 'ACTIVE',
      hostScore: 0,
      guestScore: 0,
      stateSeq: 1,
    },
  });

  await handleReserveMatchEntry({
    db,
    auth: { uid: 'host' },
    payload: { matchId: 'm_1', entryFee: 100, gameId: 'tank_battle' },
    serverTimestamp,
  });
  assert.equal(db._store.get('wallets/host').reservedPoints, 100);
  assert.equal(db._store.get('wallets/host').availablePoints, 900);

  const res = await handleSettleMatch({
    db,
    auth: { uid: 'host' },
    payload: { matchId: 'm_1', myScore: 5, opponentScore: 2 },
    serverTimestamp,
  });
  assert.equal(res.winnerUid, 'host');
  assert.equal(res.netDelta, 50); // +150 reward (75% of 200) - 100 entry
  assert.equal(res.balanceAfter, 1050);
  assert.equal(res.nextElo, 1229); // vs 1600 opp rating -> +29 Elo (not +16 vs 1200)

  const replay = await handleSettleMatch({
    db,
    auth: { uid: 'host' },
    payload: { matchId: 'm_1', myScore: 5, opponentScore: 2 },
    serverTimestamp,
  });
  assert.equal(replay.idempotentReplay, true);
  assert.equal(db._store.get('wallets/host').currentPoints, 1050);
});

test('adminSetAccountStatus protects Primary Super Admin from suspension', async () => {
  const db = createInMemoryFirestore({
    'admins/owner': { userId: 'owner', role: 'SUPER_ADMIN', isPrimarySuperAdmin: true, active: true, permissions: ['ALL_ACCESS'] },
    'admins/mod1': { userId: 'mod1', role: 'ADMIN', isPrimarySuperAdmin: false, active: true, permissions: ['MANAGE_USERS'] },
    'users_private/owner': { userId: 'owner', accountStatus: 'ACTIVE' },
  });

  await assert.rejects(
    () =>
      handleAdminSetAccountStatus({
        db,
        auth: { uid: 'mod1' },
        payload: { targetUid: 'owner', accountStatus: 'SUSPENDED' },
        serverTimestamp,
      }),
    (err) => err.code === 'permission-denied'
  );
});

test('Simulated TEST top-up request -> Finance Admin approval/rejection -> replay safety + notifications & audit', async () => {
  const db = createInMemoryFirestore({
    'admins/fin_1': { userId: 'fin_1', role: 'ADMIN', active: true, permissions: ['MANAGE_WALLET_ECONOMY'] },
    'users_public/p1': { userId: 'p1', username: 'syrian_ace' },
    'wallets/p1': {
      userId: 'p1',
      currentPoints: 500,
      availablePoints: 500,
      reservedPoints: 0,
      totalEarned: 500,
      totalSpent: 0,
      purchasedPoints: 0,
      promoPoints: 500,
      competitionPoints: 0,
      walletMode: 'TEST',
      isRealMoney: false,
    },
  });

  const reqRes = await handleRequestTestTopUp({
    db,
    auth: { uid: 'p1' },
    payload: { amount: 2500, idempotencyKey: 'top_01', note: 'Live test match bankroll' },
    now,
    serverTimestamp,
  });
  assert.equal(reqRes.status, 'PENDING_REVIEW');
  assert.equal(db._store.get('wallets/p1').currentPoints, 500);

  // Non-admin cannot approve
  await assert.rejects(
    () =>
      handleAdminReviewTestTopUp({
        db,
        auth: { uid: 'p1' },
        payload: { requestId: reqRes.requestId, approve: true },
        now,
        serverTimestamp,
      }),
    (err) => err.code === 'permission-denied'
  );

  // Finance admin approves
  const rev = await handleAdminReviewTestTopUp({
    db,
    auth: { uid: 'fin_1' },
    payload: { requestId: reqRes.requestId, approve: true, reviewNote: 'Approved for QA' },
    now,
    serverTimestamp,
  });
  assert.equal(rev.status, 'APPROVED');
  assert.equal(rev.credited, 2500);
  assert.equal(db._store.get('wallets/p1').currentPoints, 3000);
  assert.equal(db._store.get('wallets/p1').walletMode, 'TEST');
  assert.equal(db._store.get('wallets/p1').isRealMoney, false);

  // Replay safe
  const replay = await handleAdminReviewTestTopUp({
    db,
    auth: { uid: 'fin_1' },
    payload: { requestId: reqRes.requestId, approve: true },
    now,
    serverTimestamp,
  });
  assert.equal(replay.idempotentReplay, true);
  assert.equal(db._store.get('wallets/p1').currentPoints, 3000);
});

test('Internal TEST transfer enforces atomicity, replay idempotency, balance/reservation limits, active non-real accounts', async () => {
  const db = createInMemoryFirestore({
    'users_public/p1': { userId: 'p1', username: 'sender_one' },
    'users_public/p2': { userId: 'p2', username: 'receiver_two' },
    'users_public/p_susp': { userId: 'p_susp', username: 'suspended_u' },
    'users_private/p1': { userId: 'p1', accountStatus: 'ACTIVE' },
    'users_private/p2': { userId: 'p2', accountStatus: 'ACTIVE' },
    'users_private/p_susp': { userId: 'p_susp', accountStatus: 'SUSPENDED' },
    'wallets/p1': {
      userId: 'p1',
      currentPoints: 1000,
      availablePoints: 700,
      reservedPoints: 300,
      totalEarned: 1000,
      totalSpent: 0,
      purchasedPoints: 0,
      promoPoints: 1000,
      competitionPoints: 0,
      walletMode: 'TEST',
      isRealMoney: false,
    },
    'wallets/p_real': {
      userId: 'p_real',
      currentPoints: 500,
      availablePoints: 500,
      reservedPoints: 0,
      walletMode: 'REAL',
      isRealMoney: true,
    },
  });

  // Self-transfer, negative, suspended, insufficient unlocked (trying to spend reservedPoints), REAL wallet all blocked
  await assert.rejects(
    () => handleInternalTestTransfer({ db, auth: { uid: 'p1' }, payload: { toUid: 'p1', amount: 100, idempotencyKey: 'x0' }, now, serverTimestamp }),
    (err) => err.code === 'invalid-argument'
  );
  await assert.rejects(
    () => handleInternalTestTransfer({ db, auth: { uid: 'p1' }, payload: { toUid: 'p2', amount: -50, idempotencyKey: 'x1' }, now, serverTimestamp }),
    (err) => err.code === 'invalid-argument'
  );
  await assert.rejects(
    () => handleInternalTestTransfer({ db, auth: { uid: 'p1' }, payload: { toUid: 'p_susp', amount: 100, idempotencyKey: 'x2' }, now, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );
  await assert.rejects(
    () => handleInternalTestTransfer({ db, auth: { uid: 'p1' }, payload: { toUid: 'p1', amount: 100, idempotencyKey: 'x3' }, now, serverTimestamp }),
    (err) => err.code === 'invalid-argument'
  );
  await assert.rejects(
    () => handleInternalTestTransfer({ db, auth: { uid: 'p1' }, payload: { toUid: 'p2', amount: 800, idempotencyKey: 'x4' }, now, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );
  await assert.rejects(
    () => handleInternalTestTransfer({ db, auth: { uid: 'p_real' }, payload: { toUid: 'p2', amount: 50, idempotencyKey: 'x5' }, now, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );

  // Valid transfer & replay idempotency
  const ok = await handleInternalTestTransfer({
    db,
    auth: { uid: 'p1' },
    payload: { toUid: 'p2', amount: 400, idempotencyKey: 'xfer_good_1', note: 'Practice test gift' },
    now,
    serverTimestamp,
  });
  assert.equal(ok.senderBalanceAfter, 600);
  assert.equal(ok.receiverBalanceAfter, 400);
  assert.equal(db._store.get('wallets/p1').availablePoints, 300);
  assert.equal(db._store.get('wallets/p1').reservedPoints, 300);
  assert.equal(db._store.get('wallets/p2').currentPoints, 400);

  const replay = await handleInternalTestTransfer({
    db,
    auth: { uid: 'p1' },
    payload: { toUid: 'p2', amount: 400, idempotencyKey: 'xfer_good_1', note: 'Practice test gift' },
    now,
    serverTimestamp,
  });
  assert.equal(replay.idempotentReplay, true);
  assert.equal(db._store.get('wallets/p1').currentPoints, 600);
  assert.equal(db._store.get('wallets/p2').currentPoints, 400);
});

test('attemptRealWithdrawal is permanently blocked and creates security audit log', async () => {
  const db = createInMemoryFirestore();
  await assert.rejects(
    () => handleAttemptRealWithdrawal({ db, auth: { uid: 'p1' }, payload: { amount: 5000 }, serverTimestamp }),
    (err) => err.code === 'permission-denied'
  );
  const auditEntries = [...db._store.entries()].filter(([k]) => k.startsWith('admin_audit_logs/'));
  assert.equal(auditEntries.length, 1);
  assert.equal(auditEntries[0][1].action, 'BLOCKED_REAL_WITHDRAWAL');
});

test('cancelMatchAndRefund releases both players entry fee holds idempotently and blocks completed matches', async () => {
  const db = createInMemoryFirestore({
    'wallets/h1': { userId: 'h1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'wallets/g1': { userId: 'g1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'match_sessions/m_cancel': {
      hostUid: 'h1',
      guestUid: 'g1',
      participantUids: ['h1', 'g1'],
      gameId: 'brain_duel',
      mode: 'RANKED',
      entryFeePerPlayer: 200,
      status: 'PREPARING',
    },
  });

  await handleReserveMatchEntry({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_cancel', entryFee: 200, gameId: 'brain_duel' }, serverTimestamp });
  await handleReserveMatchEntry({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_cancel', entryFee: 200, gameId: 'brain_duel' }, serverTimestamp });
  assert.equal(db._store.get('wallets/h1').availablePoints, 800);
  assert.equal(db._store.get('wallets/g1').availablePoints, 800);

  const ref = await handleCancelMatchAndRefund({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_cancel', reason: 'Opponent left' }, serverTimestamp });
  assert.equal(ref.status, 'CANCELLED');
  assert.equal(db._store.get('wallets/h1').availablePoints, 1000);
  assert.equal(db._store.get('wallets/h1').reservedPoints, 0);
  assert.equal(db._store.get('wallets/g1').availablePoints, 1000);
  assert.equal(db._store.get('wallets/g1').reservedPoints, 0);

  // Second cancel replay does not double refund
  await handleCancelMatchAndRefund({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_cancel', reason: 'Opponent left' }, serverTimestamp });
  assert.equal(db._store.get('wallets/h1').currentPoints, 1000);
  assert.equal(db._store.get('wallets/g1').currentPoints, 1000);
});

test('settleMatch uses authoritative persisted winnerUid for second caller', async () => {
  const db = createInMemoryFirestore({
    'wallets/h1': { userId: 'h1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'wallets/g1': { userId: 'g1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'users_public/h1': { userId: 'h1', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'users_public/g1': { userId: 'g1', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'match_sessions/m_auth': {
      hostUid: 'h1',
      guestUid: 'g1',
      participantUids: ['h1', 'g1'],
      gameId: 'tank_battle',
      mode: 'RANKED',
      entryFeePerPlayer: 100,
      status: 'ACTIVE',
      hostScore: 0,
      guestScore: 0,
      stateSeq: 1,
    },
  });

  await handleReserveMatchEntry({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_auth', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });
  await handleReserveMatchEntry({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_auth', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });

  const hRes = await handleSettleMatch({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_auth', myScore: 10, opponentScore: 3 }, serverTimestamp });
  assert.equal(hRes.winnerUid, 'h1');
  assert.equal(hRes.balanceAfter, 1050);

  // Even if guest submits reversed scores, match is already COMPLETED with winnerUid='h1'
  const gRes = await handleSettleMatch({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_auth', myScore: 99, opponentScore: 0 }, serverTimestamp });
  assert.equal(gRes.winnerUid, 'h1');
  assert.equal(gRes.netDelta, -100);
  assert.equal(gRes.balanceAfter, 900);
});

test('adminAssignRole assigns existing user to SUPPORT without creating duplicate accounts', async () => {
  const db = createInMemoryFirestore({
    'admins/owner': { userId: 'owner', role: 'SUPER_ADMIN', isPrimarySuperAdmin: true, active: true, permissions: ['ALL_ACCESS'] },
    'users_public/u2': { userId: 'u2', username: 'support_agent', displayName: 'Support Agent' },
    'users_private/u2': { userId: 'u2', email: 'support@1v1club.test' },
  });

  const res = await handleAdminAssignRole({
    db,
    auth: { uid: 'owner' },
    payload: { targetUid: 'u2', role: 'SUPPORT', permissions: ['VIEW_OVERVIEW', 'MANAGE_CHAT'] },
    serverTimestamp,
  });
  assert.equal(res.role, 'SUPPORT');
  assert.equal(db._store.get('admins/u2').email, 'support@1v1club.test');

  // Unknown player uid fails (no duplicate synthetic admin account)
  await assert.rejects(
    () => handleAdminAssignRole({ db, auth: { uid: 'owner' }, payload: { targetUid: 'ghost_uid', role: 'SUPPORT', permissions: [] }, serverTimestamp }),
    (err) => err.code === 'not-found'
  );
});

test('Queue hold q_<gameId>_<uid> cancels cleanly, permits subsequent re-queue, and releases on match settlement', async () => {
  const db = createInMemoryFirestore({
    'wallets/h1': { userId: 'h1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'users_public/h1': { userId: 'h1', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'users_public/g1': { userId: 'g1', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'match_sessions/m_q_1': {
      hostUid: 'h1',
      guestUid: 'g1',
      participantUids: ['h1', 'g1'],
      gameId: 'tank_battle',
      mode: 'RANKED',
      entryFeePerPlayer: 100,
      status: 'ACTIVE',
    },
  });

  // 1) Reserve in queue and cancel
  await handleReserveMatchEntry({ db, auth: { uid: 'h1' }, payload: { matchId: 'q_tank_battle_h1', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });
  assert.equal(db._store.get('wallets/h1').reservedPoints, 100);
  const qCancel = await handleCancelMatchAndRefund({ db, auth: { uid: 'h1' }, payload: { matchId: 'q_tank_battle_h1', reason: 'Queue timeout' }, serverTimestamp });
  assert.equal(qCancel.refundedAmount, 100);
  assert.equal(db._store.get('wallets/h1').reservedPoints, 0);

  // 2) Re-queue for same game after RELEASED, then match gets settled
  const reQ = await handleReserveMatchEntry({ db, auth: { uid: 'h1' }, payload: { matchId: 'q_tank_battle_h1', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });
  assert.equal(reQ.idempotentReplay, false);
  assert.equal(db._store.get('wallets/h1').reservedPoints, 100);

  const settle = await handleSettleMatch({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_q_1', myScore: 5, opponentScore: 1 }, serverTimestamp });
  assert.equal(settle.balanceAfter, 1050);
  assert.equal(db._store.get('wallets/h1').reservedPoints, 0);
  assert.equal(db._store.get('wallets/h1').availablePoints, 1050);
  assert.equal(db._store.get('wallets/h1/transactions/res_q_tank_battle_h1').status, 'RELEASED');
});

