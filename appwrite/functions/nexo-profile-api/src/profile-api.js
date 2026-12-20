'use strict';

const {
  DEFAULT_PRIVACY,
  ValidationError,
  functionOnlyRowPermissions,
  sanitizePrivatePatch,
  sanitizePrivacyPatch,
  sanitizeProfilePatch,
  sanitizeProvisionInput,
  toNexoProfile,
} = require('./profile-contract');

const DATABASE_ID = 'nexo_main';
const TABLES = Object.freeze({
  profiles: 'profiles',
  private: 'member_private',
  privacy: 'profile_privacy',
});

class HttpError extends Error {
  constructor(statusCode, message) {
    super(message);
    this.statusCode = statusCode;
  }
}

function statusOf(error) {
  const value = Number(error?.code ?? error?.statusCode ?? error?.response?.code);
  return Number.isInteger(value) ? value : 500;
}

function readBody(req) {
  if (req.bodyJson && typeof req.bodyJson === 'object' && !Array.isArray(req.bodyJson)) {
    return req.bodyJson;
  }
  if (req.body && typeof req.body === 'object' && !Array.isArray(req.body)) return req.body;
  const raw = typeof req.bodyText === 'string' ? req.bodyText : req.body;
  if (typeof raw === 'string' && raw.length > 0) {
    try {
      const parsed = JSON.parse(raw);
      if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) return parsed;
    } catch (_) {
      throw new ValidationError('Request body must contain valid JSON.');
    }
  }
  return {};
}

function normalizedPath(req) {
  const path = typeof req.path === 'string' ? req.path : '/';
  return `/${path.split('?')[0].split('/').filter(Boolean).join('/')}`;
}

async function getRowOrNull(tablesDB, tableId, userId) {
  try {
    return await tablesDB.getRow({ databaseId: DATABASE_ID, tableId, rowId: userId });
  } catch (error) {
    if (statusOf(error) === 404) return null;
    throw error;
  }
}

async function ensureOwnedRow(tablesDB, tableId, userId, initialData, permissions) {
  const existing = await getRowOrNull(tablesDB, tableId, userId);
  if (existing) {
    if (existing.user_id !== userId || existing.$id !== userId) {
      throw new HttpError(409, 'Profile identity mapping is inconsistent.');
    }
    return existing;
  }

  try {
    return await tablesDB.createRow({
      databaseId: DATABASE_ID,
      tableId,
      rowId: userId,
      data: initialData,
      permissions,
    });
  } catch (error) {
    // Concurrent first-login attempts may race on the deterministic row ID.
    if (statusOf(error) === 409) {
      const createdByOtherRequest = await getRowOrNull(tablesDB, tableId, userId);
      if (createdByOtherRequest && createdByOtherRequest.$id === userId && createdByOtherRequest.user_id === userId) return createdByOtherRequest;
    }
    throw error;
  }
}

async function persistMemberSequence(tablesDB, profileRow, userId) {
  if (profileRow.member_id !== undefined && profileRow.member_id !== null) return profileRow;
  const sequence = Number(profileRow.$sequence);
  if (!Number.isSafeInteger(sequence) || sequence < 1) {
    throw new HttpError(500, 'Appwrite did not return a valid profile sequence.');
  }
  return tablesDB.updateRow({
    databaseId: DATABASE_ID,
    tableId: TABLES.profiles,
    rowId: userId,
    data: { member_id: sequence },
  });
}

async function requireExistingOwnedRow(tablesDB, tableId, userId) {
  const row = await getRowOrNull(tablesDB, tableId, userId);
  if (!row || row.$id !== userId || row.user_id !== userId) {
    throw new HttpError(404, 'Profile data is not provisioned for this account.');
  }
  return row;
}

async function updateOwnedRow(tablesDB, tableId, userId, data) {
  await requireExistingOwnedRow(tablesDB, tableId, userId);
  return tablesDB.updateRow({ databaseId: DATABASE_ID, tableId, rowId: userId, data });
}

async function authenticateExecution(req, endpoint, projectId, Client, Account) {
  const userId = req.headers?.['x-appwrite-user-id'];
  const jwt = req.headers?.['x-appwrite-user-jwt'];
  if (typeof userId !== 'string' || userId.length < 1 || userId.length > 36 || typeof jwt !== 'string' || jwt.length < 20) {
    throw new HttpError(401, 'An authenticated Appwrite user session is required.');
  }

  const jwtClient = new Client()
    .setEndpoint(endpoint)
    .setProject(projectId)
    .setJWT(jwt);
  const account = await new Account(jwtClient).get();
  if (!account?.$id || account.$id !== userId) {
    throw new HttpError(401, 'The Appwrite session identity could not be verified.');
  }
  if (account.emailVerification !== true) {
    throw new HttpError(403, 'A verified Appwrite account is required.');
  }
  return account;
}

function createHandler(config = {}) {
  const { Client, Account, TablesDB } = config;
  if (!Client || !Account || !TablesDB) {
    throw new Error('Appwrite SDK dependencies are required.');
  }
  const endpoint = config.endpoint || process.env.APPWRITE_FUNCTION_API_ENDPOINT || 'https://sgp.cloud.appwrite.io/v1';
  const projectId = config.projectId || process.env.APPWRITE_FUNCTION_PROJECT_ID;
  return async ({ req, res, log, error }) => {
    try {
      if (!projectId) throw new HttpError(503, 'Appwrite Function project configuration is missing.');
      const account = await authenticateExecution(req, endpoint, projectId, Client, Account);
      const apiKey = req.headers?.['x-appwrite-key'];
      if (typeof apiKey !== 'string' || apiKey.length < 20) {
        throw new HttpError(503, 'The Function-scoped API key is unavailable.');
      }

      // The execution API key is ephemeral and scoped only to TablesDB row reads/writes.
      const adminClient = new Client().setEndpoint(endpoint).setProject(projectId).setKey(apiKey);
      const tablesDB = new TablesDB(adminClient);
      const userId = account.$id; // Never accept a user ID from the request body.
      // Explicitly empty row grants ensure users cannot bypass Function validation
      // through a direct TablesDB client. The scoped Function API key handles I/O.
      const permissions = functionOnlyRowPermissions();
      const path = normalizedPath(req);
      const method = String(req.method || 'GET').toUpperCase();
      const body = readBody(req);

      if (path === '/health' && method === 'GET') {
        return res.json({ ok: true, service: 'nexo-profile-api', authenticated: true });
      }

      if (path === '/profile/provision' && method === 'POST') {
        const input = sanitizeProvisionInput(body);
        const now = new Date().toISOString();
        let profile = await ensureOwnedRow(
          tablesDB,
          TABLES.profiles,
          userId,
          {
            user_id: userId,
            ...input,
            account_status: 'active',
            email_verified: Boolean(account.emailVerification),
            phone_verified: Boolean(account.phoneVerification),
            created_at: now,
            updated_at: now,
          },
          permissions,
        );
        profile = await persistMemberSequence(tablesDB, profile, userId);
        const privateInfo = await ensureOwnedRow(
          tablesDB,
          TABLES.private,
          userId,
          { user_id: userId },
          permissions,
        );
        const privacy = await ensureOwnedRow(
          tablesDB,
          TABLES.privacy,
          userId,
          { user_id: userId, ...DEFAULT_PRIVACY },
          permissions,
        );
        return res.json({
          ok: true,
          profile: toNexoProfile(profile),
          privateInfo,
          privacy,
        }, 201);
      }

      if (path === '/profile/me' && method === 'GET') {
        const [profile, privateInfo, privacy] = await Promise.all([
          requireExistingOwnedRow(tablesDB, TABLES.profiles, userId),
          requireExistingOwnedRow(tablesDB, TABLES.private, userId),
          requireExistingOwnedRow(tablesDB, TABLES.privacy, userId),
        ]);
        return res.json({ ok: true, profile: toNexoProfile(profile), privateInfo, privacy });
      }

      if (path === '/profile/me' && method === 'PATCH') {
        const update = sanitizeProfilePatch(body);
        update.updated_at = new Date().toISOString();
        const row = await updateOwnedRow(tablesDB, TABLES.profiles, userId, update);
        return res.json({ ok: true, profile: toNexoProfile(row) });
      }

      if (path === '/profile/me/private' && method === 'PATCH') {
        const update = sanitizePrivatePatch(body);
        const row = await updateOwnedRow(tablesDB, TABLES.private, userId, update);
        return res.json({ ok: true, privateInfo: row });
      }

      if (path === '/profile/me/privacy' && method === 'GET') {
        const row = await requireExistingOwnedRow(tablesDB, TABLES.privacy, userId);
        return res.json({ ok: true, privacy: row });
      }

      if (path === '/profile/me/privacy' && method === 'PATCH') {
        const update = sanitizePrivacyPatch(body);
        const row = await updateOwnedRow(tablesDB, TABLES.privacy, userId, update);
        return res.json({ ok: true, privacy: row });
      }

      // Cross-member reads remain intentionally unavailable until friendship, block,
      // custom-audience and profile-lock enforcement data are migrated and tested.
      if (path.startsWith('/profile/member/')) {
        throw new HttpError(501, 'Cross-member profile access is disabled until relationship and block checks are available.');
      }

      throw new HttpError(404, 'Profile API route not found.');
    } catch (caught) {
      const status = caught instanceof HttpError || caught instanceof ValidationError
        ? caught.statusCode
        : statusOf(caught);
      if (status === 501) return res.json({ ok: false, error: caught.message }, 501);
      if (status === 503) return res.json({ ok: false, error: 'Profile service is temporarily unavailable.' }, 503);
      if (status >= 500) {
        error?.(`NEXO profile API internal failure (${status}).`);
        return res.json({ ok: false, error: 'Profile service is temporarily unavailable.' }, 500);
      }
      if (status === 409) return res.json({ ok: false, error: 'The profile conflicts with an existing record.' }, 409);
      if (status === 404) return res.json({ ok: false, error: caught.message }, 404);
      if (status === 401 || status === 403) return res.json({ ok: false, error: 'Authentication is required for this operation.' }, status);
      if (status === 400) return res.json({ ok: false, error: caught.message }, 400);
      log?.('NEXO profile API request rejected.');
      return res.json({ ok: false, error: 'Request could not be completed.' }, status >= 400 && status < 500 ? status : 500);
    }
  };
}

module.exports = { createHandler };
