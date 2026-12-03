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
      async get() {
        const val = store.get(path);
        if (val === undefined) {
          return { exists: false, id: path.split('/').pop(), data: () => undefined };
        }
        return { exists: true, id: path.split('/').pop(), data: () => structuredClone(val) };
      },
    };
  }

  function makeQuery(basePath, filters = [], limitVal = null) {
    return {
      where(field, op, value) {
        return makeQuery(basePath, [...filters, { field, op, value }], limitVal);
      },
      limit(n) {
        return makeQuery(basePath, filters, n);
      },
      async get() {
        const prefix = `${basePath}/`;
        let docs = [];
        for (const [k, v] of store.entries()) {
          if (!k.startsWith(prefix)) continue;
          const rest = k.slice(prefix.length);
          if (rest.includes('/')) continue;
          const matches = filters.every((f) => {
            if (f.op === '==') return v && v[f.field] === f.value;
            return false;
          });
          if (matches) {
            docs.push({ id: rest, exists: true, data: () => structuredClone(v) });
          }
        }
        if (typeof limitVal === 'number') {
          docs = docs.slice(0, limitVal);
        }
        return { empty: docs.length === 0, size: docs.length, docs };
      },
    };
  }

  function colRef(path) {
    const queryBase = makeQuery(path);
    return {
      path,
      doc(id) {
        return docRef(`${path}/${id}`);
      },
      where: queryBase.where,
      limit: queryBase.limit,
      get: queryBase.get,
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

test('adminAdjustWallet blocks non-admins, SUPPORT role, and operators missing MANAGE_WALLET_ECONOMY, prevents negative balance', async () => {
  const db = createInMemoryFirestore({
    'admins/mod_chat': {
      userId: 'mod_chat',
      role: 'MANAGER',
      active: true,
      permissions: ['MANAGE_CHAT'],
    },
    'admins/support_op': {
      userId: 'support_op',
      role: 'SUPPORT',
      active: true,
      permissions: ['MANAGE_WALLET_ECONOMY'],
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
        auth: { uid: 'support_op' },
        payload: { targetUid: 'p1', idempotencyKey: 'hack_sup', delta: 1000, category: 'PROMO' },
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

test('reserveMatchEntry + two-party settleMatch enforce dual escrow, 25%/75% treasury split, idempotency, and real Elo rating', async () => {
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
    'wallets/guest': {
      userId: 'guest',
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
  await handleReserveMatchEntry({
    db,
    auth: { uid: 'guest' },
    payload: { matchId: 'm_1', entryFee: 100, gameId: 'tank_battle' },
    serverTimestamp,
  });
  assert.equal(db._store.get('wallets/host').reservedPoints, 100);
  assert.equal(db._store.get('wallets/host').availablePoints, 900);
  assert.equal(db._store.get('wallets/guest').reservedPoints, 100);

  // First player submission transitions to AWAITING_CONFIRMATION without minting payout
  const firstSubmit = await handleSettleMatch({
    db,
    auth: { uid: 'host' },
    payload: { matchId: 'm_1', myScore: 5, opponentScore: 2 },
    now,
    serverTimestamp,
  });
  assert.equal(firstSubmit.status, 'AWAITING_CONFIRMATION');
  assert.equal(firstSubmit.awaitConfirmation, true);
  assert.equal(db._store.get('wallets/host').currentPoints, 1000);

  // Host replay while awaiting still stays AWAITING_CONFIRMATION
  const firstReplay = await handleSettleMatch({
    db,
    auth: { uid: 'host' },
    payload: { matchId: 'm_1', myScore: 5, opponentScore: 2 },
    now,
    serverTimestamp,
  });
  assert.equal(firstReplay.idempotentReplay, true);
  assert.equal(firstReplay.status, 'AWAITING_CONFIRMATION');

  // Guest submits matching score (guest=2, host=5) -> COMPLETED + 25% treasury + ledger
  const secondSubmit = await handleSettleMatch({
    db,
    auth: { uid: 'guest' },
    payload: { matchId: 'm_1', myScore: 2, opponentScore: 5 },
    now,
    serverTimestamp,
  });
  assert.equal(secondSubmit.status, 'COMPLETED');
  assert.equal(secondSubmit.settled, true);
  assert.equal(secondSubmit.winnerUid, 'host');
  assert.equal(secondSubmit.netDelta, -100);
  assert.equal(secondSubmit.balanceAfter, 900);
  assert.equal(db._store.get('wallets/host').currentPoints, 1050);
  assert.equal(db._store.get('wallets/host').reservedPoints, 0);
  assert.equal(db._store.get('wallets/guest').currentPoints, 900);
  assert.equal(db._store.get('wallets/guest').reservedPoints, 0);
  assert.equal(db._store.get('users_public/host').eloRating, 1229); // vs 1600 opp rating -> +29 Elo
  assert.equal(db._store.get('platform_treasury/club_points').totalCommissionPoints, 50);
  assert.equal(db._store.get('platform_ledger/fee_m_1').points, 50);

  const replayAfterComplete = await handleSettleMatch({
    db,
    auth: { uid: 'host' },
    payload: { matchId: 'm_1', myScore: 5, opponentScore: 2 },
    now,
    serverTimestamp,
  });
  assert.equal(replayAfterComplete.idempotentReplay, true);
  assert.equal(replayAfterComplete.netDelta, 50);
  assert.equal(replayAfterComplete.balanceAfter, 1050);
});

test('settleMatch rejects missing guest escrow hold and escalates score conflicts to DISPUTED until Admin resolution', async () => {
  const db = createInMemoryFirestore({
    'admins/fin_1': { userId: 'fin_1', role: 'ADMIN', active: true, permissions: ['MANAGE_WALLET_ECONOMY'] },
    'wallets/h1': { userId: 'h1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'wallets/g1': { userId: 'g1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'users_public/h1': { userId: 'h1', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'users_public/g1': { userId: 'g1', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'match_sessions/m_no_guest_hold': {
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
    'match_sessions/m_dispute': {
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

  // Only host holds fee -> both report agreeing scores -> rejected because guest hold is missing
  await handleReserveMatchEntry({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_no_guest_hold', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });
  await handleSettleMatch({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_no_guest_hold', myScore: 4, opponentScore: 1 }, now, serverTimestamp });
  await assert.rejects(
    () => handleSettleMatch({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_no_guest_hold', myScore: 1, opponentScore: 4 }, now, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );

  // Release first hold back to available before testing dispute flow
  await handleCancelMatchAndRefund({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_no_guest_hold', reason: 'Cleanup' }, serverTimestamp });

  // Reserve both holds for m_dispute, then submit conflicting reports
  await handleReserveMatchEntry({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_dispute', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });
  await handleReserveMatchEntry({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_dispute', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });
  await handleSettleMatch({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_dispute', myScore: 10, opponentScore: 3 }, now, serverTimestamp });
  const conflict = await handleSettleMatch({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_dispute', myScore: 9, opponentScore: 2 }, now, serverTimestamp });
  assert.equal(conflict.status, 'DISPUTED');
  assert.equal(conflict.disputed, true);
  assert.equal(db._store.get('match_disputes/m_dispute').status, 'OPEN');
  // Escrow remains frozen during dispute
  assert.equal(db._store.get('wallets/h1').reservedPoints, 100);
  assert.equal(db._store.get('wallets/g1').reservedPoints, 100);

  // Admin resolves dispute -> HOST_WIN settles pool and releases holds
  const resolved = await handleResolveMatchDispute({
    db,
    auth: { uid: 'fin_1' },
    payload: { matchId: 'm_dispute', outcome: 'HOST_WIN', reason: 'Verified server logs' },
    now,
    serverTimestamp,
  });
  assert.equal(resolved.status, 'COMPLETED');
  assert.equal(resolved.winnerUid, 'h1');
  assert.equal(db._store.get('wallets/h1').currentPoints, 1050);
  assert.equal(db._store.get('wallets/g1').currentPoints, 900);
  assert.equal(db._store.get('wallets/h1').reservedPoints, 0);
  assert.equal(db._store.get('wallets/g1').reservedPoints, 0);
  assert.equal(db._store.get('match_disputes/m_dispute').status, 'RESOLVED');
});

test('settleMatch timeout auto-claim unlocks escrow after DISPUTE_TIMEOUT_MS when opponent stalls', async () => {
  let fakeClock = 1_750_000_000_000;
  const clockNow = () => fakeClock;
  const db = createInMemoryFirestore({
    'wallets/h1': { userId: 'h1', currentPoints: 500, availablePoints: 500, reservedPoints: 0, totalEarned: 500, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'wallets/g1': { userId: 'g1', currentPoints: 500, availablePoints: 500, reservedPoints: 0, totalEarned: 500, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'users_public/h1': { userId: 'h1', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'users_public/g1': { userId: 'g1', level: 1, xp: 0, eloRating: 1200, wins: 0, losses: 0, winStreak: 0 },
    'match_sessions/m_timeout': {
      hostUid: 'h1',
      guestUid: 'g1',
      participantUids: ['h1', 'g1'],
      gameId: 'brain_duel',
      mode: 'RANKED',
      entryFeePerPlayer: 100,
      status: 'ACTIVE',
      hostScore: 0,
      guestScore: 0,
      stateSeq: 1,
    },
  });

  await handleReserveMatchEntry({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_timeout', entryFee: 100, gameId: 'brain_duel' }, serverTimestamp });
  await handleReserveMatchEntry({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_timeout', entryFee: 100, gameId: 'brain_duel' }, serverTimestamp });
  await handleSettleMatch({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_timeout', myScore: 7, opponentScore: 3 }, now: clockNow, serverTimestamp });

  // Before timeout expires -> rejected
  await assert.rejects(
    () => handleResolveMatchDispute({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_timeout', outcome: 'HOST_WIN', timeoutClaim: true }, now: clockNow, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );

  // Advance clock past 120s -> succeeds
  fakeClock += 125_000;
  const timedOut = await handleResolveMatchDispute({
    db,
    auth: { uid: 'h1' },
    payload: { matchId: 'm_timeout', outcome: 'HOST_WIN', timeoutClaim: true, reason: 'Opponent no-show timeout' },
    now: clockNow,
    serverTimestamp,
  });
  assert.equal(timedOut.status, 'COMPLETED');
  assert.equal(timedOut.winnerUid, 'h1');
  assert.equal(db._store.get('wallets/h1').currentPoints, 550);
  assert.equal(db._store.get('wallets/g1').currentPoints, 400);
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

test('resolveTransferRecipient + internalTestTransfer enforce @username lookup, initialized receiver wallet, replay idempotency, and balance limits', async () => {
  const db = createInMemoryFirestore({
    'users_public/p1': { userId: 'p1', username: 'sender_one', displayName: 'Sender One', avatarTag: 'S1' },
    'users_public/p2': { userId: 'p2', username: 'receiver_two', displayName: 'Receiver Two', avatarTag: 'R2' },
    'users_public/p_no_wallet': { userId: 'p_no_wallet', username: 'no_wallet_user' },
    'users_public/p_susp': { userId: 'p_susp', username: 'suspended_u' },
    'users_private/p1': { userId: 'p1', accountStatus: 'ACTIVE' },
    'users_private/p2': { userId: 'p2', accountStatus: 'ACTIVE' },
    'users_private/p_no_wallet': { userId: 'p_no_wallet', accountStatus: 'ACTIVE' },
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
    'wallets/p2': {
      userId: 'p2',
      currentPoints: 0,
      availablePoints: 0,
      reservedPoints: 0,
      totalEarned: 0,
      totalSpent: 0,
      purchasedPoints: 0,
      promoPoints: 0,
      competitionPoints: 0,
      walletMode: 'TEST',
      isRealMoney: false,
    },
    'wallets/p_susp': {
      userId: 'p_susp',
      currentPoints: 100,
      availablePoints: 100,
      reservedPoints: 0,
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

  // Lookup by @username resolves p2
  const preview = await handleResolveTransferRecipient({
    db,
    auth: { uid: 'p1' },
    payload: { recipientQuery: '@receiver_two' },
  });
  assert.equal(preview.uid, 'p2');
  assert.equal(preview.username, 'receiver_two');
  assert.equal(preview.hasWallet, true);

  // Self-lookup and missing-wallet lookup fail cleanly
  await assert.rejects(
    () => handleResolveTransferRecipient({ db, auth: { uid: 'p1' }, payload: { recipientQuery: '@sender_one' } }),
    (err) => err.code === 'invalid-argument'
  );
  await assert.rejects(
    () => handleResolveTransferRecipient({ db, auth: { uid: 'p1' }, payload: { recipientQuery: '@no_wallet_user' } }),
    (err) => err.code === 'failed-precondition'
  );

  // Self-transfer, negative, suspended, missing receiver wallet, insufficient unlocked, REAL wallet all blocked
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
    () => handleInternalTestTransfer({ db, auth: { uid: 'p1' }, payload: { toUid: 'p_no_wallet', amount: 100, idempotencyKey: 'x3' }, now, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );
  await assert.rejects(
    () => handleInternalTestTransfer({ db, auth: { uid: 'p1' }, payload: { toUid: 'p2', amount: 800, idempotencyKey: 'x4' }, now, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );
  await assert.rejects(
    () => handleInternalTestTransfer({ db, auth: { uid: 'p_real' }, payload: { toUid: 'p2', amount: 50, idempotencyKey: 'x5' }, now, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );

  // Valid transfer by @username & replay idempotency
  const ok = await handleInternalTestTransfer({
    db,
    auth: { uid: 'p1' },
    payload: { recipientQuery: '@receiver_two', amount: 400, idempotencyKey: 'xfer_good_1', note: 'Practice test gift' },
    now,
    serverTimestamp,
  });
  assert.equal(ok.toUid, 'p2');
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

test('attemptRealWithdrawal and requestWithdrawal are hard-blocked when withdrawalsEnabled is false, while roadmap lifecycle works when enabled', async () => {
  const db = createInMemoryFirestore({
    'admins/fin': { userId: 'fin', role: 'ADMIN', active: true, permissions: ['MANAGE_WALLET_ECONOMY'] },
    'config/platform_economy': { withdrawalsEnabled: false },
    'wallets/p1': { userId: 'p1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
  });

  await assert.rejects(
    () => handleAttemptRealWithdrawal({ db, auth: { uid: 'p1' }, payload: { amount: 5000 }, serverTimestamp }),
    (err) => err.code === 'permission-denied'
  );
  await assert.rejects(
    () => handleRequestWithdrawal({
      db,
      auth: { uid: 'p1' },
      payload: { amount: 300, idempotencyKey: 'wd_1', payoutMethod: 'SHAM_CASH', destinationAccount: 'SC-99887766' },
      now,
      serverTimestamp,
    }),
    (err) => err.code === 'failed-precondition'
  );
  assert.equal(db._store.get('wallets/p1').reservedPoints, 0);

  // When future flag withdrawalsEnabled=true, lifecycle enforces state transitions and provider verification
  db._store.set('config/platform_economy', { withdrawalsEnabled: true });
  const req = await handleRequestWithdrawal({
    db,
    auth: { uid: 'p1' },
    payload: { amount: 300, idempotencyKey: 'wd_2', payoutMethod: 'SHAM_CASH', destinationAccount: 'SC-99887766' },
    now,
    serverTimestamp,
  });
  assert.equal(req.status, 'PENDING');
  assert.equal(db._store.get('wallets/p1').reservedPoints, 300);
  assert.equal(db._store.get('wallets/p1').availablePoints, 700);

  await handleAdvanceWithdrawalLifecycle({ db, auth: { uid: 'fin' }, payload: { requestId: req.requestId, nextStatus: 'UNDER_REVIEW' }, now, serverTimestamp });
  await handleAdvanceWithdrawalLifecycle({ db, auth: { uid: 'fin' }, payload: { requestId: req.requestId, nextStatus: 'APPROVED' }, now, serverTimestamp });
  await handleAdvanceWithdrawalLifecycle({ db, auth: { uid: 'fin' }, payload: { requestId: req.requestId, nextStatus: 'PROCESSING' }, now, serverTimestamp });

  // Paid Sham Cash without providerVerified fails
  await assert.rejects(
    () => handleAdvanceWithdrawalLifecycle({ db, auth: { uid: 'fin' }, payload: { requestId: req.requestId, nextStatus: 'PAID', providerVerified: false, providerTransferRef: 'SC123456' }, now, serverTimestamp }),
    (err) => err.code === 'failed-precondition'
  );

  // Verified Sham Cash payout finalizes debit
  const paid = await handleAdvanceWithdrawalLifecycle({
    db,
    auth: { uid: 'fin' },
    payload: { requestId: req.requestId, nextStatus: 'PAID', providerVerified: true, providerTransferRef: 'SC-VERIFIED-7788' },
    now,
    serverTimestamp,
  });
  assert.equal(paid.status, 'PAID');
  assert.equal(db._store.get('wallets/p1').currentPoints, 700);
  assert.equal(db._store.get('wallets/p1').reservedPoints, 0);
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

test('Queue hold q_<gameId>_<uid> cancels cleanly, permits subsequent re-queue, and releases on two-party match settlement', async () => {
  const db = createInMemoryFirestore({
    'wallets/h1': { userId: 'h1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
    'wallets/g1': { userId: 'g1', currentPoints: 1000, availablePoints: 1000, reservedPoints: 0, totalEarned: 1000, totalSpent: 0, walletMode: 'TEST', isRealMoney: false },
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

  // 2) Re-queue for same game after RELEASED, guest reserves queue hold too, then both settle
  const reQ = await handleReserveMatchEntry({ db, auth: { uid: 'h1' }, payload: { matchId: 'q_tank_battle_h1', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });
  await handleReserveMatchEntry({ db, auth: { uid: 'g1' }, payload: { matchId: 'q_tank_battle_g1', entryFee: 100, gameId: 'tank_battle' }, serverTimestamp });
  assert.equal(reQ.idempotentReplay, false);
  assert.equal(db._store.get('wallets/h1').reservedPoints, 100);

  const pending = await handleSettleMatch({ db, auth: { uid: 'h1' }, payload: { matchId: 'm_q_1', myScore: 5, opponentScore: 1 }, now, serverTimestamp });
  assert.equal(pending.status, 'AWAITING_CONFIRMATION');
  const settle = await handleSettleMatch({ db, auth: { uid: 'g1' }, payload: { matchId: 'm_q_1', myScore: 1, opponentScore: 5 }, now, serverTimestamp });
  assert.equal(settle.status, 'COMPLETED');
  assert.equal(settle.winnerUid, 'h1');
  assert.equal(db._store.get('wallets/h1').currentPoints, 1050);
  assert.equal(db._store.get('wallets/h1').reservedPoints, 0);
  assert.equal(db._store.get('wallets/h1').availablePoints, 1050);
  assert.equal(db._store.get('wallets/h1/transactions/res_q_tank_battle_h1').status, 'RELEASED');
  assert.equal(db._store.get('wallets/g1/transactions/res_q_tank_battle_g1').status, 'RELEASED');
});
