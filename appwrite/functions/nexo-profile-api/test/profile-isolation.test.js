'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { createHandler } = require('../src/profile-api');

class Client {
  setEndpoint(value) { this.endpoint = value; return this; }
  setProject(value) { this.project = value; return this; }
  setJWT(value) { this.jwt = value; return this; }
  setKey(value) { this.key = value; return this; }
}

class Account {
  constructor(client) { this.client = client; }
  async get() {
    const identities = new Map([
      ['alpha-user-jwt-token-for-isolation-test', 'member-alpha'],
      ['bravo-user-jwt-token-for-isolation-test', 'member-bravo'],
    ]);
    const id = identities.get(this.client.jwt);
    if (!id) throw Object.assign(new Error('Invalid JWT'), { code: 401 });
    return { $id: id, emailVerification: true, phoneVerification: false };
  }
}

class FakeTablesDB {
  constructor() { this.rows = new Map(); this.sequence = 0; }
  key(tableId, rowId) { return `${tableId}:${rowId}`; }
  async getRow({ tableId, rowId }) {
    const row = this.rows.get(this.key(tableId, rowId));
    if (!row) throw Object.assign(new Error('Not found'), { code: 404 });
    return structuredClone(row);
  }
  async createRow({ tableId, rowId, data, permissions }) {
    const key = this.key(tableId, rowId);
    if (this.rows.has(key)) throw Object.assign(new Error('Already exists'), { code: 409 });
    const row = {
      ...structuredClone(data),
      $id: rowId,
      $sequence: ++this.sequence,
      $permissions: structuredClone(permissions),
    };
    this.rows.set(key, row);
    return structuredClone(row);
  }
  async updateRow({ tableId, rowId, data }) {
    const key = this.key(tableId, rowId);
    const current = this.rows.get(key);
    if (!current) throw Object.assign(new Error('Not found'), { code: 404 });
    const updated = { ...current, ...structuredClone(data) };
    this.rows.set(key, updated);
    return structuredClone(updated);
  }
}

const tablesDB = new FakeTablesDB();
const handler = createHandler({
  Client,
  Account,
  TablesDB: class { constructor() { return tablesDB; } },
  endpoint: 'https://sgp.cloud.appwrite.io/v1',
  projectId: 'nexo-isolation-test',
});

async function request(userId, jwt, path, method = 'GET', body = {}) {
  const output = {};
  const result = await handler({
    req: {
      path,
      method,
      bodyJson: body,
      headers: {
        'x-appwrite-user-id': userId,
        'x-appwrite-user-jwt': jwt,
        'x-appwrite-key': 'ephemeral-test-api-key-long-enough',
      },
    },
    res: {
      json(payload, status = 200) {
        output.status = status;
        output.payload = payload;
        return output;
      },
    },
    log() {},
    error() {},
  });
  return result || output;
}

test('two verified identities cannot read or overwrite each other profile rows', async () => {
  const alpha = await request(
    'member-alpha', 'alpha-user-jwt-token-for-isolation-test',
    '/profile/provision', 'POST', { username: 'member.alpha', first_name: 'Alpha' },
  );
  const bravo = await request(
    'member-bravo', 'bravo-user-jwt-token-for-isolation-test',
    '/profile/provision', 'POST', { username: 'member.bravo', first_name: 'Bravo' },
  );
  assert.equal(alpha.status, 201);
  assert.equal(bravo.status, 201);
  assert.equal(alpha.payload.profile.id, 'member-alpha');
  assert.equal(bravo.payload.profile.id, 'member-bravo');
  assert.notEqual(alpha.payload.profile.member_id, bravo.payload.profile.member_id);

  const bravoUpdate = await request(
    'member-bravo', 'bravo-user-jwt-token-for-isolation-test',
    '/profile/me', 'PATCH', { first_name: 'Bravo Updated' },
  );
  assert.equal(bravoUpdate.status, 200);
  assert.equal(bravoUpdate.payload.profile.first_name, 'Bravo Updated');

  const alphaRead = await request(
    'member-alpha', 'alpha-user-jwt-token-for-isolation-test', '/profile/me',
  );
  const bravoRead = await request(
    'member-bravo', 'bravo-user-jwt-token-for-isolation-test', '/profile/me',
  );
  assert.equal(alphaRead.status, 200);
  assert.equal(bravoRead.status, 200);
  assert.equal(alphaRead.payload.profile.username, 'member.alpha');
  assert.equal(alphaRead.payload.profile.first_name, 'Alpha');
  assert.equal(bravoRead.payload.profile.username, 'member.bravo');
  assert.equal(bravoRead.payload.profile.first_name, 'Bravo Updated');

  const crossMemberRead = await request(
    'member-bravo', 'bravo-user-jwt-token-for-isolation-test', '/profile/member/member-alpha',
  );
  assert.equal(crossMemberRead.status, 501);

  for (const table of ['profiles', 'member_private', 'profile_privacy']) {
    for (const userId of ['member-alpha', 'member-bravo']) {
      const row = tablesDB.rows.get(`${table}:${userId}`);
      assert.ok(row, `Expected ${table}:${userId} to be provisioned`);
      assert.deepEqual(row.$permissions, [], `Expected ${table}:${userId} to deny direct client access`);
    }
  }
});
