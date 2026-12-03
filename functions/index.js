'use strict';

const admin = require('firebase-admin');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { onCall, HttpsError } = require('firebase-functions/v2/https');

const {
  DomainError,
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
} = require('./lib/financialCore');

const DATABASE_ID = 'ai-studio-android-1v1club-fd9b4690-6757-469f-911a-ae311ba0f8d8';

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = getFirestore(admin.app(), DATABASE_ID);
const serverTimestamp = () => FieldValue.serverTimestamp();
const now = () => Date.now();

function mapError(err) {
  if (err instanceof HttpsError) return err;
  if (err instanceof DomainError) {
    return new HttpsError(err.code, err.message);
  }
  return new HttpsError('internal', err && err.message ? err.message : 'Internal server error');
}

function wrapCallable(handler) {
  return onCall({ enforceAppCheck: true, cors: false }, async (request) => {
    try {
      return await handler(request);
    } catch (err) {
      throw mapError(err);
    }
  });
}

exports.purchasePackage = wrapCallable((request) =>
  handlePurchasePackage({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
    // Fail-closed until real Google Play Developer API / Sham Cash merchant secret verifier is bound via Secret Manager
    verifyReceipt: null,
  })
);

exports.submitShamCashVerification = wrapCallable((request) =>
  handleSubmitShamCashVerification({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.adminReviewShamCash = wrapCallable((request) =>
  handleAdminReviewShamCash({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.adminAdjustWallet = wrapCallable((request) =>
  handleAdminAdjustWallet({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.reserveMatchEntry = wrapCallable((request) =>
  handleReserveMatchEntry({
    db,
    auth: request.auth,
    payload: request.data,
    serverTimestamp,
  })
);

exports.settleMatch = wrapCallable((request) =>
  handleSettleMatch({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.submitMatchResult = wrapCallable((request) =>
  handleSettleMatch({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.resolveMatchDispute = wrapCallable((request) =>
  handleResolveMatchDispute({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.adminSetAccountStatus = wrapCallable((request) =>
  handleAdminSetAccountStatus({
    db,
    auth: request.auth,
    payload: request.data,
    serverTimestamp,
  })
);

exports.attemptRealWithdrawal = wrapCallable((request) =>
  handleAttemptRealWithdrawal({
    db,
    auth: request.auth,
    payload: request.data,
    serverTimestamp,
  })
);

exports.requestTestTopUp = wrapCallable((request) =>
  handleRequestTestTopUp({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.requestPointsPurchase = wrapCallable((request) =>
  handleRequestTestTopUp({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.adminReviewTestTopUp = wrapCallable((request) =>
  handleAdminReviewTestTopUp({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.resolveTransferRecipient = wrapCallable((request) =>
  handleResolveTransferRecipient({
    db,
    auth: request.auth,
    payload: request.data,
  })
);

exports.internalTestTransfer = wrapCallable((request) =>
  handleInternalTestTransfer({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.cancelMatchAndRefund = wrapCallable((request) =>
  handleCancelMatchAndRefund({
    db,
    auth: request.auth,
    payload: request.data,
    serverTimestamp,
  })
);

exports.adminAssignRole = wrapCallable((request) =>
  handleAdminAssignRole({
    db,
    auth: request.auth,
    payload: request.data,
    serverTimestamp,
  })
);

exports.requestWithdrawal = wrapCallable((request) =>
  handleRequestWithdrawal({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);

exports.advanceWithdrawalLifecycle = wrapCallable((request) =>
  handleAdvanceWithdrawalLifecycle({
    db,
    auth: request.auth,
    payload: request.data,
    now,
    serverTimestamp,
  })
);
