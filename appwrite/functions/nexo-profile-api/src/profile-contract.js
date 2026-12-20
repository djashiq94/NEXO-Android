'use strict';

class ValidationError extends Error {
  constructor(message) {
    super(message);
    this.name = 'ValidationError';
    this.statusCode = 400;
  }
}

const DEFAULT_PRIVACY = Object.freeze({
  profile_visibility: 'friends',
  dob_visibility: 'only_me',
  friend_list_visibility: 'friends',
  online_status_visibility: 'friends',
  last_active_visibility: 'friends',
  friend_request_permission: 'friends_of_friends',
  following_permission: 'everyone',
  allow_name_discovery: true,
  allow_username_discovery: true,
  profile_locked: false,
});

const PROFILE_FIELDS = Object.freeze({
  username: { max: 20 },
  first_name: { max: 100 },
  last_name: { max: 100 },
  bio: { max: 5000 },
  city: { max: 128 },
  hometown: { max: 128 },
});

const PRIVATE_FIELDS = Object.freeze({
  date_of_birth: { max: 10 },
  gender: { max: 64 },
  education: { max: 255 },
  workplace: { max: 255 },
  mobile_number: { max: 32 },
});

const PRIVACY_ENUMS = Object.freeze({
  profile_visibility: ['public', 'friends', 'only_me'],
  dob_visibility: ['public', 'friends', 'only_me'],
  friend_list_visibility: ['public', 'friends', 'only_me'],
  online_status_visibility: ['public', 'friends', 'nobody'],
  last_active_visibility: ['public', 'friends', 'nobody'],
  friend_request_permission: ['everyone', 'friends_of_friends', 'nobody'],
  following_permission: ['everyone', 'friends', 'nobody'],
});

const PRIVACY_BOOLEAN_FIELDS = Object.freeze([
  'allow_name_discovery',
  'allow_username_discovery',
  'profile_locked',
]);

function requirePlainObject(value, label = 'Request body') {
  if (!value || typeof value !== 'object' || Array.isArray(value)) {
    throw new ValidationError(`${label} must be a JSON object.`);
  }
  return value;
}

function rejectUnknownKeys(input, allowed, label) {
  for (const key of Object.keys(input)) {
    if (!allowed.includes(key)) {
      throw new ValidationError(`${label} contains an unsupported field: ${key}.`);
    }
  }
}

function cleanText(value, field, max, { required = false } = {}) {
  if (value === undefined) {
    if (required) throw new ValidationError(`${field} is required.`);
    return undefined;
  }
  if (value === null) return null;
  if (typeof value !== 'string') {
    throw new ValidationError(`${field} must be a string or null.`);
  }
  const cleaned = value.trim();
  if (required && cleaned.length === 0) throw new ValidationError(`${field} is required.`);
  if (cleaned.length > max) throw new ValidationError(`${field} exceeds ${max} characters.`);
  return cleaned.length === 0 ? null : cleaned;
}

function validateUsername(value) {
  const username = cleanText(value, 'username', 20, { required: true }).toLowerCase();
  if (!/^[a-z0-9._]{4,20}$/.test(username)) {
    throw new ValidationError('username must contain 4–20 lowercase letters, numbers, dots or underscores.');
  }
  return username;
}

function sanitizeProvisionInput(value) {
  const input = requirePlainObject(value);
  const allowed = ['username', 'first_name', 'last_name'];
  rejectUnknownKeys(input, allowed, 'Profile provisioning');
  return {
    username: validateUsername(input.username),
    first_name: cleanText(input.first_name ?? '', 'first_name', PROFILE_FIELDS.first_name.max) ?? null,
    last_name: cleanText(input.last_name ?? '', 'last_name', PROFILE_FIELDS.last_name.max) ?? null,
  };
}

function sanitizeProfilePatch(value) {
  const input = requirePlainObject(value);
  const allowed = Object.keys(PROFILE_FIELDS);
  rejectUnknownKeys(input, allowed, 'Profile update');
  const output = {};
  for (const [field, rules] of Object.entries(PROFILE_FIELDS)) {
    if (!(field in input)) continue;
    output[field] = field === 'username'
      ? validateUsername(input[field])
      : cleanText(input[field], field, rules.max);
  }
  if (Object.keys(output).length === 0) throw new ValidationError('No supported profile fields were supplied.');
  return output;
}

function isValidCalendarDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const [year, month, day] = value.split('-').map(Number);
  const date = new Date(Date.UTC(year, month - 1, day));
  return date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
}

function sanitizePrivatePatch(value) {
  const input = requirePlainObject(value);
  const allowed = Object.keys(PRIVATE_FIELDS);
  rejectUnknownKeys(input, allowed, 'Private information update');
  const output = {};
  for (const [field, rules] of Object.entries(PRIVATE_FIELDS)) {
    if (!(field in input)) continue;
    const cleaned = cleanText(input[field], field, rules.max);
    if (field === 'date_of_birth' && cleaned !== null && cleaned !== undefined && !isValidCalendarDate(cleaned)) {
      throw new ValidationError('date_of_birth must be a valid YYYY-MM-DD calendar date.');
    }
    output[field] = cleaned;
  }
  if (Object.keys(output).length === 0) throw new ValidationError('No supported private fields were supplied.');
  return output;
}

function sanitizePrivacyPatch(value) {
  const input = requirePlainObject(value);
  const allowed = [...Object.keys(PRIVACY_ENUMS), ...PRIVACY_BOOLEAN_FIELDS];
  rejectUnknownKeys(input, allowed, 'Privacy update');
  const output = {};
  for (const [field, choices] of Object.entries(PRIVACY_ENUMS)) {
    if (!(field in input)) continue;
    const setting = input[field];
    if (typeof setting !== 'string' || !choices.includes(setting)) {
      const suffix = field === 'friend_list_visibility'
        ? ' Custom audiences are disabled until their membership table and checks are migrated.'
        : '';
      throw new ValidationError(`${field} has an unsupported value.${suffix}`);
    }
    output[field] = setting;
  }
  for (const field of PRIVACY_BOOLEAN_FIELDS) {
    if (!(field in input)) continue;
    if (typeof input[field] !== 'boolean') throw new ValidationError(`${field} must be a boolean.`);
    output[field] = input[field];
  }
  if (Object.keys(output).length === 0) throw new ValidationError('No supported privacy fields were supplied.');
  return output;
}

// Client SDK access is intentionally not granted to any row. All reads and writes
// must pass through the authenticated Function so field allowlists cannot be bypassed.
function functionOnlyRowPermissions() {
  return [];
}

function toNexoProfile(row) {
  const sequence = row.$sequence ?? row.member_id;
  return {
    id: row.$id,
    member_id: sequence === undefined || sequence === null ? null : Number(sequence),
    username: row.username,
    first_name: row.first_name ?? '',
    last_name: row.last_name ?? '',
    profile_photo_url: row.profile_photo_url ?? null,
    cover_photo_url: row.cover_photo_url ?? null,
    bio: row.bio ?? null,
    city: row.city ?? null,
    hometown: row.hometown ?? null,
    account_status: row.account_status ?? 'active',
    email_verified: Boolean(row.email_verified),
    phone_verified: Boolean(row.phone_verified),
  };
}

module.exports = {
  DEFAULT_PRIVACY,
  ValidationError,
  functionOnlyRowPermissions,
  sanitizePrivatePatch,
  sanitizePrivacyPatch,
  sanitizeProfilePatch,
  sanitizeProvisionInput,
  toNexoProfile,
};
