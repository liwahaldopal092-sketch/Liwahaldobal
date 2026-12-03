const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const { test, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');
const path = require('node:path');

const PROJECT_ID = process.env.GCP_PROJECT || 'gen-lang-client-0599204369';
const [EMULATOR_HOST, EMULATOR_PORT_STR] = (process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085').split(':');
const EMULATOR_PORT = parseInt(EMULATOR_PORT_STR, 10);

let testEnv;

function tsPast(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function dbFor(uid, token = {}) {
  if (!uid) {
    return testEnv.unauthenticatedContext().firestore();
  }
  return testEnv.authenticatedContext(uid, token).firestore();
}

before(async () => {
  const rules = fs.readFileSync(path.join(__dirname, 'firestore.rules'), 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: EMULATOR_HOST,
      port: EMULATOR_PORT,
      rules,
    },
  });
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test('Unauthenticated access is denied everywhere', async () => {
  const anon = dbFor(null);
  await assertFails(anon.collection('config').doc('platform_init').get());
  await assertFails(anon.collection('users_public').doc('p1').get());
  await assertFails(anon.collection('wallets').doc('p1').get());
  await assertFails(anon.collection('users_public').doc('p1').set({ userId: 'p1' }));
});

test('One-time Super Admin setup claims platform_init immutably and rejects subsequent hijacks', async () => {
  const adminUid = 'admin_uid_1';
  const hijackUid = 'attacker_uid_2';
  const adminDb = dbFor(adminUid, {
    email: 'owner@1v1club.prod',
    email_verified: true,
  });
  const hijackDb = dbFor(hijackUid, {
    email: 'attacker@evil.com',
    email_verified: true,
  });

  const created = tsPast();
  const batch = adminDb.batch();
  batch.set(adminDb.collection('config').doc('platform_init'), {
    initialized: true,
    superAdminUid: adminUid,
    superAdminEmail: 'owner@1v1club.prod',
    initializedAt: created,
  });
  batch.set(adminDb.collection('admins').doc(adminUid), {
    userId: adminUid,
    email: 'owner@1v1club.prod',
    username: 'founder_admin',
    displayName: 'Platform Founder',
    role: 'SUPER_ADMIN',
    isPrimarySuperAdmin: true,
    active: true,
    permissions: ['ALL_ACCESS'],
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(batch.commit());

  // Re-claiming or overwriting platform_init must fail
  await assertFails(
    hijackDb.collection('config').doc('platform_init').set({
      initialized: true,
      superAdminUid: hijackUid,
      superAdminEmail: 'attacker@evil.com',
      initializedAt: tsPast(),
    })
  );
  await assertFails(
    adminDb.collection('config').doc('platform_init').update({ superAdminUid: hijackUid })
  );
  await assertFails(adminDb.collection('config').doc('platform_init').delete());

  // Ordinary user cannot self-promote to admin
  await assertFails(
    hijackDb.collection('admins').doc(hijackUid).set({
      userId: hijackUid,
      email: 'attacker@evil.com',
      username: 'fake_admin',
      displayName: 'Attacker',
      role: 'SUPER_ADMIN',
      isPrimarySuperAdmin: false,
      active: true,
      permissions: ['ALL_ACCESS'],
      createdAt: tsPast(),
      updatedAt: tsPast(),
    })
  );
});

test('Player registration starts with zero fake balance & clean stats, with strict PII isolation', async () => {
  const p1Db = dbFor('player_1', { email: 'p1@example.com', email_verified: true });
  const p2Db = dbFor('player_2', { email: 'p2@example.com', email_verified: true });
  const created = tsPast(5000);

  // Fake balance or pre-inflated Elo must fail
  await assertFails(
    p1Db.collection('wallets').doc('player_1').set({
      userId: 'player_1',
      currentPoints: 5000,
      availablePoints: 5000,
      reservedPoints: 0,
      totalEarned: 5000,
      totalSpent: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    p1Db.collection('users_public').doc('player_1').set({
      userId: 'player_1',
      username: 'cheater_p1',
      displayName: 'Cheater',
      avatarTag: 'CH',
      level: 50,
      xp: 9999,
      eloRating: 2400,
      wins: 100,
      losses: 0,
      winStreak: 50,
      favoriteGame: 'rocket',
      online: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Clean zero-start onboarding succeeds (matches Kotlin create payloads with @DocumentId excluded)
  await assertSucceeds(
    p1Db.collection('users_public').doc('player_1').set({
      userId: 'player_1',
      username: 'real_player_1',
      displayName: 'Player One',
      avatarTag: 'PO',
      photoUrl: null,
      level: 1,
      xp: 0,
      eloRating: 1200,
      wins: 0,
      losses: 0,
      winStreak: 0,
      favoriteGame: 'rocket',
      online: true,
      lastSeenAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    p1Db.collection('users_private').doc('player_1').set({
      userId: 'player_1',
      email: 'p1@example.com',
      phone: null,
      referralCode: '1V1P1001',
      referredByCode: null,
      accountStatus: 'ACTIVE',
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    p1Db.collection('wallets').doc('player_1').set({
      userId: 'player_1',
      currentPoints: 0,
      availablePoints: 0,
      reservedPoints: 0,
      totalEarned: 0,
      totalSpent: 0,
      purchasedPoints: 0,
      promoPoints: 0,
      competitionPoints: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Tampered future timestamp must fail
  await assertFails(
    p1Db.collection('users_public').doc('player_1').update({
      displayName: 'FutureHacker',
      updatedAt: new Date(Date.now() + 120_000),
    })
  );

  // Player 2 can read Player 1 public card, CANNOT read Player 1 private PII or wallet
  await assertSucceeds(p2Db.collection('users_public').doc('player_1').get());
  await assertFails(p2Db.collection('users_private').doc('player_1').get());
  await assertFails(p2Db.collection('wallets').doc('player_1').get());
  await assertFails(p2Db.collection('users_private').where('userId', '==', 'player_1').get());
});

test('Matchmaking queue enforces deterministic key, atomic pairing, 25%/75% pool invariant, and terminal lock', async () => {
  const p1Db = dbFor('player_1', { email: 'p1@example.com', email_verified: true });
  const p2Db = dbFor('player_2', { email: 'p2@example.com', email_verified: true });
  const p3Db = dbFor('player_3', { email: 'p3@example.com', email_verified: true });
  const created = tsPast(5000);

  // Non-deterministic queue doc ID is rejected
  await assertFails(
    p1Db.collection('matchmaking_queue').doc('random_id').set({
      userId: 'player_1',
      username: 'player_one',
      gameId: 'rocket',
      mode: 'CLASSIC_1V1',
      playStyle: 'NORMAL',
      eloRating: 1200,
      entryFee: 100,
      status: 'SEARCHING',
      createdAt: created,
      updatedAt: created,
    })
  );

  // Deterministic {gameId}_{userId} queue ticket succeeds
  await assertSucceeds(
    p1Db.collection('matchmaking_queue').doc('rocket_player_1').set({
      userId: 'player_1',
      username: 'player_one',
      photoUrl: null,
      gameId: 'rocket',
      mode: 'CLASSIC_1V1',
      playStyle: 'NORMAL',
      eloRating: 1200,
      entryFee: 100,
      status: 'SEARCHING',
      matchSessionId: null,
      opponentUid: null,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid 25%/75% economics (e.g., trying to award 100% pool with 0 fee) fails rules
  await assertFails(
    p2Db.collection('match_sessions').doc('bad_match').set({
      hostUid: 'player_1',
      guestUid: 'player_2',
      hostUsername: 'player_one',
      guestUsername: 'player_two',
      participantUids: ['player_1', 'player_2'],
      gameId: 'rocket',
      mode: 'CLASSIC_1V1',
      playStyle: 'NORMAL',
      entryFeePerPlayer: 100,
      totalPool: 200,
      platformFee: 0,
      winnerReward: 200,
      status: 'PREPARING',
      hostReady: false,
      guestReady: false,
      hostScore: 0,
      guestScore: 0,
      hostSubmitted: false,
      guestSubmitted: false,
      winnerUid: null,
      stateSeq: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Odd pool parity check: entryFee 75 -> totalPool 150 -> platformFee 37 (Kotlin 150*25/100) / winnerReward 113
  await assertSucceeds(
    p2Db.collection('match_sessions').doc('odd_pool_match').set({
      hostUid: 'player_1',
      guestUid: 'player_2',
      hostUsername: 'player_one',
      guestUsername: 'player_two',
      participantUids: ['player_1', 'player_2'],
      gameId: 'rocket',
      mode: 'RANKED',
      playStyle: 'REAL_TIME',
      entryFeePerPlayer: 75,
      totalPool: 150,
      platformFee: 37,
      winnerReward: 113,
      status: 'PREPARING',
      hostReady: false,
      guestReady: false,
      hostScore: 0,
      guestScore: 0,
      hostSubmitted: false,
      guestSubmitted: false,
      winnerUid: null,
      stateSeq: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid atomic pairing batch by player_2 claiming player_1's SEARCHING queue ticket
  const matchId = 'match_rocket_001';
  const pairedAt = tsPast(3000);
  const pairBatch = p2Db.batch();
  pairBatch.set(p2Db.collection('match_sessions').doc(matchId), {
    hostUid: 'player_1',
    guestUid: 'player_2',
    hostUsername: 'player_one',
    guestUsername: 'player_two',
    participantUids: ['player_1', 'player_2'],
    gameId: 'rocket',
    mode: 'CLASSIC_1V1',
    playStyle: 'NORMAL',
    entryFeePerPlayer: 100,
    totalPool: 200,
    platformFee: 50,
    winnerReward: 150,
    status: 'PREPARING',
    hostReady: false,
    guestReady: true,
    hostScore: 0,
    guestScore: 0,
    hostSubmitted: false,
    guestSubmitted: false,
    winnerUid: null,
    stateSeq: 0,
    createdAt: pairedAt,
    updatedAt: pairedAt,
  });
  pairBatch.update(p2Db.collection('matchmaking_queue').doc('rocket_player_1'), {
    status: 'MATCHED',
    matchSessionId: matchId,
    opponentUid: 'player_2',
    updatedAt: pairedAt,
  });
  await assertSucceeds(pairBatch.commit());

  // Non-participant player_3 cannot read or write the match session
  await assertFails(p3Db.collection('match_sessions').doc(matchId).get());
  await assertFails(
    p3Db.collection('match_sessions').doc(matchId).collection('events').doc('evt_1').set({
      senderUid: 'player_3',
      participantUids: ['player_1', 'player_2'],
      eventType: 'SCORE',
      seq: 1,
      score: 99,
      payload: '{}',
      createdAt: tsPast(2000),
    })
  );

  // Host becomes ready -> ACTIVE; gameplay event succeeds; completion locks terminal state
  await assertSucceeds(
    p1Db.collection('match_sessions').doc(matchId).update({
      hostReady: true,
      status: 'ACTIVE',
      updatedAt: tsPast(2000),
    })
  );
  await assertSucceeds(
    p1Db.collection('match_sessions').doc(matchId).collection('events').doc('evt_1').set({
      senderUid: 'player_1',
      participantUids: ['player_1', 'player_2'],
      eventType: 'ROUND_SCORE',
      seq: 1,
      score: 5,
      payload: '{"goal":true}',
      createdAt: tsPast(1500),
    })
  );
  await assertSucceeds(
    p1Db.collection('match_sessions').doc(matchId).update({
      hostScore: 5,
      guestScore: 3,
      stateSeq: 2,
      updatedAt: tsPast(1000),
    })
  );

  // Zero-trust rule: participants CANNOT directly self-settle COMPLETED or DISPUTED (Cloud Functions Admin SDK only)
  await assertFails(
    p1Db.collection('match_sessions').doc(matchId).update({
      hostScore: 5,
      guestScore: 3,
      hostSubmitted: true,
      guestSubmitted: true,
      winnerUid: 'player_1',
      status: 'COMPLETED',
      stateSeq: 3,
      updatedAt: tsPast(800),
    })
  );

  await assertFails(
    p2Db.collection('match_sessions').doc(matchId).update({
      guestScore: 99,
      winnerUid: 'player_2',
      status: 'COMPLETED',
      stateSeq: 3,
      updatedAt: tsPast(500),
    })
  );
});

test('Direct chats and platform_config enforce participant and admin isolation', async () => {
  const adminDb = dbFor('admin_1', {
    email: 'liwahaldopal092@gmail.com',
    email_verified: true,
  });
  const p1Db = dbFor('player_1', { email: 'p1@example.com', email_verified: true });
  const p3Db = dbFor('player_3', { email: 'p3@example.com', email_verified: true });
  const now = tsPast(3000);

  // Non-admin cannot modify platform_config; bootstrapped owner can
  await assertFails(
    p1Db.collection('platform_config').doc('economy').set({
      configType: 'ECONOMY',
      updatedBy: 'player_1',
      payloadJson: '{}',
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection('platform_config').doc('economy').set({
      configType: 'ECONOMY',
      updatedBy: 'admin_1',
      payloadJson: '{"feePercent":25,"winnerPercent":75}',
      updatedAt: now,
    })
  );
  await assertSucceeds(p1Db.collection('platform_config').doc('economy').get());

  // Direct chat between player_1 and player_2 is invisible to player_3
  await assertSucceeds(
    p1Db.collection('direct_chats').doc('chat_1_2').set({
      participantUids: ['player_1', 'player_2'],
      lastMessagePreview: 'Ready for match?',
      lastSenderId: 'player_1',
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Db.collection('direct_chats').where('participantUids', 'array-contains', 'player_1').get()
  );
  await assertFails(p3Db.collection('direct_chats').doc('chat_1_2').get());
  await assertFails(p3Db.collection('direct_chats').get());
});

test('Four+ players registration, discovery, and presence heartbeats work for all accounts', async () => {
  const uids = ['player_1', 'player_2', 'player_3', 'player_4'];
  const created = tsPast(5000);
  for (let i = 0; i < uids.length; i++) {
    const uid = uids[i];
    const db = dbFor(uid, { email: `${uid}@example.com`, email_verified: true });
    await assertSucceeds(
      db.collection('users_public').doc(uid).set({
        userId: uid,
        username: `gladiator_${i + 1}`,
        displayName: `Gladiator ${i + 1}`,
        avatarTag: `G${i + 1}`,
        level: 1,
        xp: 0,
        eloRating: 1200,
        wins: 0,
        losses: 0,
        winStreak: 0,
        favoriteGame: 'tank_battle',
        online: true,
        lastSeenAt: created,
        createdAt: created,
        updatedAt: created,
      })
    );
  }

  const p4Db = dbFor('player_4', { email: 'player_4@example.com', email_verified: true });
  const listSnap = await assertSucceeds(p4Db.collection('users_public').limit(250).get());
  if (listSnap.size !== 4) {
    throw new Error(`Expected 4 users_public docs, got ${listSnap.size}`);
  }

  // Presence toggle allowed for owner, rejected for other user
  await assertSucceeds(
    p4Db.collection('users_public').doc('player_4').update({
      online: false,
      lastSeenAt: tsPast(1000),
      updatedAt: tsPast(1000),
    })
  );
  await assertFails(
    p4Db.collection('users_public').doc('player_1').update({
      online: false,
      lastSeenAt: tsPast(1000),
      updatedAt: tsPast(1000),
    })
  );
});

test('Admin wallet credit (2500 SYP), owner fee reserve/refund, and cross-user isolation', async () => {
  const adminDb = dbFor('admin_1', {
    email: 'liwahaldopal092@gmail.com',
    email_verified: true,
  });
  const p1Db = dbFor('player_1', { email: 'p1@example.com', email_verified: true });
  const p2Db = dbFor('player_2', { email: 'p2@example.com', email_verified: true });
  const created = tsPast(5000);

  await assertSucceeds(
    p1Db.collection('wallets').doc('player_1').set({
      userId: 'player_1',
      currentPoints: 0,
      availablePoints: 0,
      reservedPoints: 0,
      totalEarned: 0,
      totalSpent: 0,
      purchasedPoints: 0,
      promoPoints: 0,
      competitionPoints: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin credits 2500 SYP and logs immutable tx
  await assertSucceeds(
    adminDb.collection('wallets').doc('player_1').update({
      currentPoints: 2500,
      availablePoints: 2500,
      reservedPoints: 0,
      totalEarned: 2500,
      promoPoints: 2500,
      updatedAt: tsPast(3000),
    })
  );
  await assertSucceeds(
    adminDb.collection('wallets').doc('player_1').collection('transactions').doc('tx_adm_2500').set({
      userId: 'player_1',
      txRef: 'TX-ADM-2500',
      typeName: 'ADMIN_ADJUSTMENT',
      amount: 2500,
      balanceBefore: 0,
      balanceAfter: 2500,
      feeAmount: 0,
      pointCategory: 'PROMO',
      description: 'Admin credit 2500 SYP',
      status: 'COMPLETED',
      createdAt: tsPast(3000),
    })
  );

  // Zero-trust rule: Player CANNOT directly mutate own wallet balance or switch walletMode to REAL
  await assertFails(
    p1Db.collection('wallets').doc('player_1').update({
      currentPoints: 2500,
      availablePoints: 2400,
      reservedPoints: 100,
      updatedAt: tsPast(2000),
    })
  );
  await assertFails(
    adminDb.collection('wallets').doc('player_1').update({
      currentPoints: 2500,
      availablePoints: 2500,
      reservedPoints: 0,
      walletMode: 'REAL',
      isRealMoney: true,
      updatedAt: tsPast(2000),
    })
  );

  // Invalid wallet math (available + reserved != current) is rejected even for admins
  await assertFails(
    adminDb.collection('wallets').doc('player_1').update({
      currentPoints: 2500,
      availablePoints: 2500,
      reservedPoints: 100,
      updatedAt: tsPast(1500),
    })
  );

  // Player CANNOT directly forge MATCH_ENTRY_RESERVE or MATCH_REWARD_PAYOUT transaction docs
  await assertFails(
    p1Db.collection('wallets').doc('player_1').collection('transactions').doc('forged_payout').set({
      userId: 'player_1',
      txRef: 'TX-FORGE',
      typeName: 'MATCH_REWARD_PAYOUT',
      amount: 1000,
      balanceBefore: 2500,
      balanceAfter: 3500,
      feeAmount: 0,
      pointCategory: 'COMPETITION',
      description: 'Forged match reward',
      status: 'COMPLETED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: tsPast(1200),
    })
  );

  // Cross-user cannot read or adjust player_1 wallet
  await assertFails(p2Db.collection('wallets').doc('player_1').get());
  await assertFails(
    p2Db.collection('wallets').doc('player_1').update({
      currentPoints: 0,
      availablePoints: 0,
      reservedPoints: 0,
      updatedAt: tsPast(1000),
    })
  );
});

test('Direct chat rich messages, read receipts, reactions, and WebRTC call_sessions isolation', async () => {
  const p1Db = dbFor('player_1', { email: 'p1@example.com', email_verified: true });
  const p2Db = dbFor('player_2', { email: 'p2@example.com', email_verified: true });
  const p3Db = dbFor('player_3', { email: 'p3@example.com', email_verified: true });
  const created = tsPast(4000);

  await assertSucceeds(
    p1Db.collection('direct_chats').doc('conv_player_1__player_2').set({
      participantUids: ['player_1', 'player_2'],
      lastMessagePreview: 'Challenge Duel!',
      lastMessageType: 'CHALLENGE_INVITE',
      lastSenderId: 'player_1',
      unreadByUids: ['player_2'],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    p1Db.collection('direct_chats').doc('conv_player_1__player_2').collection('messages').doc('msg_1').set({
      senderId: 'player_1',
      senderUsername: 'gladiator_1',
      participantUids: ['player_1', 'player_2'],
      messageType: 'CHALLENGE_INVITE',
      bodyText: 'Join Tank Battle?',
      gameId: 'tank_battle',
      roomCode: 'TNK-101',
      readByUids: ['player_1'],
      reactions: {},
      deletedBySender: false,
      createdAt: created,
    })
  );

  // Recipient marks read & reacts; outsider cannot read or update
  await assertSucceeds(
    p2Db.collection('direct_chats').doc('conv_player_1__player_2').collection('messages').doc('msg_1').update({
      readByUids: ['player_1', 'player_2'],
      reactions: { player_2: '🔥' },
    })
  );
  await assertFails(
    p3Db.collection('direct_chats').doc('conv_player_1__player_2').collection('messages').doc('msg_1').get()
  );

  // WebRTC call_sessions & ICE candidates
  await assertSucceeds(
    p1Db.collection('call_sessions').doc('call_1_2').set({
      callerId: 'player_1',
      calleeId: 'player_2',
      callerName: 'Gladiator 1',
      calleeName: 'Gladiator 2',
      participantUids: ['player_1', 'player_2'],
      status: 'RINGING',
      sdpOffer: 'v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n',
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    p2Db.collection('call_sessions').doc('call_1_2').update({
      sdpAnswer: 'v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n',
      status: 'ANSWERED',
      updatedAt: tsPast(2000),
    })
  );
  await assertSucceeds(
    p1Db.collection('call_sessions').doc('call_1_2').collection('candidates').doc('cand_1').set({
      senderId: 'player_1',
      participantUids: ['player_1', 'player_2'],
      sdpMid: 'audio',
      sdpMLineIndex: 0,
      candidate: 'candidate:1 1 UDP 2122252543 192.0.2.1 54321 typ host',
      createdAt: tsPast(1500),
    })
  );
  await assertFails(p3Db.collection('call_sessions').doc('call_1_2').get());
  await assertFails(p3Db.collection('call_sessions').doc('call_1_2').collection('candidates').doc('cand_1').get());
});

test('Granular admin permissions, SUPPORT role, test_topup_requests, admin_audit_logs, notifications, and collectionGroup ledger', async () => {
  const ownerDb = dbFor('owner_uid', { email: 'liwahaldopal092@gmail.com', email_verified: true });
  const chatModDb = dbFor('chat_mod', { email: 'mod@1v1club.prod', email_verified: true });
  const financeOpDb = dbFor('fin_op', { email: 'finance@1v1club.prod', email_verified: true });
  const supportDb = dbFor('support_op', { email: 'support@1v1club.prod', email_verified: true });
  const p1Db = dbFor('player_1', { email: 'p1@example.com', email_verified: true });
  const p2Db = dbFor('player_2', { email: 'p2@example.com', email_verified: true });
  const created = tsPast(5000);

  await assertSucceeds(
    ownerDb.collection('admins').doc('chat_mod').set({
      userId: 'chat_mod',
      email: 'mod@1v1club.prod',
      username: 'chat_moderator',
      displayName: 'Chat Moderator',
      role: 'MANAGER',
      isPrimarySuperAdmin: false,
      active: true,
      permissions: ['MANAGE_CHAT', 'VIEW_OVERVIEW'],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ownerDb.collection('admins').doc('fin_op').set({
      userId: 'fin_op',
      email: 'finance@1v1club.prod',
      username: 'finance_admin',
      displayName: 'Finance Operator',
      role: 'ADMIN',
      isPrimarySuperAdmin: false,
      active: true,
      permissions: ['MANAGE_WALLET_ECONOMY', 'VIEW_TRANSACTIONS'],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ownerDb.collection('admins').doc('support_op').set({
      userId: 'support_op',
      email: 'support@1v1club.prod',
      username: 'support_agent',
      displayName: 'Support Agent',
      role: 'SUPPORT',
      isPrimarySuperAdmin: false,
      active: true,
      permissions: ['VIEW_OVERVIEW', 'MANAGE_CHAT', 'VIEW_REPORTS'],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    p1Db.collection('users_public').doc('player_1').set({
      userId: 'player_1',
      username: 'player_one',
      displayName: 'Player One',
      avatarTag: 'PO',
      photoUrl: null,
      level: 1,
      xp: 0,
      eloRating: 1200,
      wins: 0,
      losses: 0,
      winStreak: 0,
      favoriteGame: 'tank_battle',
      online: true,
      lastSeenAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    p1Db.collection('wallets').doc('player_1').set({
      userId: 'player_1',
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
      createdAt: created,
      updatedAt: created,
    })
  );

  // Chat moderator and Support agent CANNOT read/write wallets or private profiles; Finance operator CAN update wallet
  await assertFails(chatModDb.collection('wallets').doc('player_1').get());
  await assertFails(supportDb.collection('wallets').doc('player_1').get());
  await assertFails(chatModDb.collection('users_private').doc('player_1').get());
  await assertSucceeds(
    financeOpDb.collection('wallets').doc('player_1').update({
      currentPoints: 1000,
      availablePoints: 1000,
      reservedPoints: 0,
      totalEarned: 1000,
      promoPoints: 1000,
      walletMode: 'TEST',
      isRealMoney: false,
      updatedAt: tsPast(3000),
    })
  );
  await assertSucceeds(
    financeOpDb.collection('wallets').doc('player_1').collection('transactions').doc('tx_fin_1').set({
      userId: 'player_1',
      txRef: 'TX-FIN-1',
      typeName: 'ADMIN_ADJUSTMENT',
      amount: 1000,
      balanceBefore: 0,
      balanceAfter: 1000,
      feeAmount: 0,
      pointCategory: 'PROMO',
      description: '[TEST] Finance credit',
      status: 'COMPLETED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: tsPast(2500),
    })
  );

  // Finance admin can query collectionGroup('transactions'); outsiders/support cannot
  await assertSucceeds(financeOpDb.collectionGroup('transactions').limit(50).get());
  await assertFails(p2Db.collectionGroup('transactions').limit(50).get());
  await assertFails(supportDb.collectionGroup('transactions').limit(50).get());

  // Simulated TEST top-up request: player creates PENDING_REVIEW, cannot create APPROVED or approve own request; fin_op updates to APPROVED
  await assertFails(
    p1Db.collection('test_topup_requests').doc('topup_bad').set({
      userId: 'player_1',
      username: 'player_one',
      amount: 5000,
      note: 'Self-approved attempt',
      status: 'APPROVED',
      walletMode: 'TEST',
      isRealMoney: false,
      createdAt: tsPast(2000),
      updatedAt: tsPast(2000),
    })
  );
  await assertSucceeds(
    p1Db.collection('test_topup_requests').doc('topup_ok').set({
      userId: 'player_1',
      username: 'player_one',
      amount: 5000,
      note: 'Live test top-up request',
      status: 'PENDING_REVIEW',
      walletMode: 'TEST',
      isRealMoney: false,
      reviewedBy: null,
      reviewNote: null,
      createdAt: tsPast(2000),
      updatedAt: tsPast(2000),
      reviewedAt: null,
    })
  );
  await assertFails(p1Db.collection('test_topup_requests').doc('topup_ok').update({ status: 'APPROVED', updatedAt: tsPast(1500) }));
  await assertFails(p2Db.collection('test_topup_requests').doc('topup_ok').get());
  await assertSucceeds(
    financeOpDb.collection('test_topup_requests').doc('topup_ok').update({
      status: 'APPROVED',
      reviewedBy: 'fin_op',
      reviewNote: 'Verified for QA',
      reviewedAt: tsPast(1400),
      updatedAt: tsPast(1400),
    })
  );

  // Admin Audit Logs: owner writes immutable log, non-audit role/players blocked from reading/deleting
  await assertSucceeds(
    ownerDb.collection('admin_audit_logs').doc('aud_1').set({
      actorUserId: 'owner_uid',
      actorRole: 'SUPER_ADMIN',
      action: 'ASSIGN_ROLE_SUPPORT',
      targetType: 'USER',
      targetId: 'support_op',
      details: 'Assigned support_op to SUPPORT role',
      createdAt: tsPast(1500),
    })
  );
  await assertSucceeds(ownerDb.collection('admin_audit_logs').limit(20).get());
  await assertFails(p1Db.collection('admin_audit_logs').limit(20).get());
  await assertFails(ownerDb.collection('admin_audit_logs').doc('aud_1').delete());

  // Persistent Notifications: owner/admin creates, target player reads & marks read, outsider blocked
  await assertSucceeds(
    financeOpDb.collection('notifications').doc('ntf_1').set({
      targetUserId: 'player_1',
      category: 'WALLET_UPDATE',
      titleAr: 'تمت إضافة رصيد تجريبي',
      titleEn: 'TEST Credit Added',
      bodyAr: '+1000 ل.س (تجريبي)',
      bodyEn: '+1000 SYP (TEST)',
      referenceId: 'tx_fin_1',
      isRead: false,
      createdAt: tsPast(1300),
    })
  );
  await assertFails(p2Db.collection('notifications').doc('ntf_1').get());
  await assertSucceeds(p1Db.collection('notifications').doc('ntf_1').update({ isRead: true }));

  // Player CANNOT forge ADMIN_ADJUSTMENT or VERIFIED_PACKAGE_PURCHASE ledger docs
  await assertFails(
    p1Db.collection('wallets').doc('player_1').collection('transactions').doc('spoof_adm').set({
      userId: 'player_1',
      txRef: 'TX-SPOOF',
      typeName: 'ADMIN_ADJUSTMENT',
      amount: 99999,
      balanceBefore: 1000,
      balanceAfter: 100999,
      feeAmount: 0,
      pointCategory: 'PROMO',
      description: 'Forged admin adjustment',
      status: 'COMPLETED',
      createdAt: tsPast(2000),
    })
  );

  // Player CANNOT jump XP or Elo past single-match bounds
  await assertFails(
    p1Db.collection('users_public').doc('player_1').update({
      level: 50,
      xp: 9999,
      eloRating: 3000,
      wins: 1,
      losses: 0,
      winStreak: 1,
      updatedAt: tsPast(1500),
    })
  );
  await assertSucceeds(
    p1Db.collection('users_public').doc('player_1').update({
      level: 1,
      xp: 120,
      eloRating: 1216,
      wins: 1,
      losses: 0,
      winStreak: 1,
      updatedAt: tsPast(1500),
    })
  );

  // chat_mod CANNOT write platform_config, fin_op CAN write economy_global
  await assertFails(
    chatModDb.collection('platform_config').doc('economy_global').set({
      configType: 'ECONOMY',
      updatedBy: 'chat_mod',
      payloadJson: '{"commissionPercent":25}',
      updatedAt: tsPast(1200),
    })
  );
  await assertSucceeds(
    financeOpDb.collection('platform_config').doc('economy_global').set({
      configType: 'ECONOMY',
      updatedBy: 'fin_op',
      payloadJson: '{"commissionPercent":25,"winnerPercent":75}',
      updatedAt: tsPast(1200),
    })
  );

  // Owner can update photoUrl and photoStoragePath
  await assertSucceeds(
    p1Db.collection('users_public').doc('player_1').update({
      photoUrl: 'https://firebasestorage.googleapis.com/v0/b/demo/o/avatar.jpg',
      photoStoragePath: 'avatars/player_1/avatar_1.jpg',
      updatedAt: tsPast(1100),
    })
  );

  // Server-only financial core collections reject client writes while allowing scoped admin reads
  await assertFails(
    ownerDb.collection('platform_ledger').doc('led_1').set({
      txId: 'led_1',
      uid: 'player_1',
      type: 'FORGED',
      points: 1000,
    })
  );
  await assertFails(
    ownerDb.collection('platform_treasury').doc('club_points').set({
      totalCommissionPoints: 99999,
    })
  );
  await assertFails(
    p1Db.collection('match_disputes').doc('m_disp_1').set({
      matchId: 'm_disp_1',
      participantUids: ['player_1', 'player_2'],
      status: 'OPEN',
    })
  );
  await assertFails(
    p1Db.collection('withdrawal_requests').doc('wd_1').set({
      userId: 'player_1',
      amount: 500,
      status: 'PENDING',
    })
  );

  // idempotencyKeys are locked against all client access (Cloud Functions Admin SDK only)
  await assertFails(ownerDb.collection('idempotencyKeys').doc('k1').set({ uid: 'owner_uid' }));
  await assertFails(p1Db.collection('idempotencyKeys').doc('k1').get());
});
