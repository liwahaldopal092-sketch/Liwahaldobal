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
