'use strict';

const crypto = require('crypto');
const path = require('path');
const express = require('express');
const cors = require('cors');
const { Pool } = require('pg');

const PORT = Number(process.env.PORT || 3000);
const NODE_ENV = process.env.NODE_ENV || 'development';
// Sessiya kaliti: env bo'lmasa bazada saqlanadi, shunda server qayta ishga tushganda sessiyalar buzilmaydi.
let SESSION_SECRET = process.env.SESSION_SECRET || '';

function normalizeConnectionString(raw) {
  let value = String(raw || '').trim();
  if (value.toLowerCase().startsWith('psql ')) {
    value = value.slice(5).trim();
  }
  if (
    (value.startsWith("'") && value.endsWith("'")) ||
    (value.startsWith('"') && value.endsWith('"'))
  ) {
    value = value.slice(1, -1).trim();
  }
  return value;
}

const rawDbUrl = normalizeConnectionString(process.env.NEON_DATABASE_URL || process.env.DATABASE_URL || '');
const pool = rawDbUrl && rawDbUrl !== 'NEON_DATABASE_URL_DEFAULT_VALUE'
  ? new Pool({
      connectionString: rawDbUrl,
      ssl: { rejectUnauthorized: NODE_ENV === 'production' && process.env.PG_STRICT_SSL === 'true' ? true : false },
      max: 12,
      idleTimeoutMillis: 25000,
      connectionTimeoutMillis: 10000
    })
  : null;

const SCHEMA_STATEMENTS = [
  `CREATE TABLE IF NOT EXISTS centers (
    id TEXT PRIMARY KEY,
    owner_uid TEXT NOT NULL DEFAULT '',
    name TEXT NOT NULL DEFAULT 'Ta''lim Nazorati Markazi',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    admin_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    admin_code_hash TEXT NOT NULL DEFAULT '',
    last_admin_key TEXT NOT NULL DEFAULT '',
    test_weight BIGINT NOT NULL DEFAULT 50,
    attendance_weight BIGINT NOT NULL DEFAULT 25,
    homework_weight BIGINT NOT NULL DEFAULT 25,
    parent_portal_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    last_invite_key TEXT NOT NULL DEFAULT '',
    latest_app_version_code BIGINT NOT NULL DEFAULT 0,
    latest_app_version_name TEXT NOT NULL DEFAULT '',
    update_download_url TEXT NOT NULL DEFAULT '',
    update_notes TEXT NOT NULL DEFAULT '',
    github_update_repo TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL DEFAULT 'ACTIVE',
    plan TEXT NOT NULL DEFAULT 'PRO',
    max_students BIGINT NOT NULL DEFAULT 500,
    render_portal_url TEXT NOT NULL DEFAULT '',
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS status TEXT NOT NULL DEFAULT 'ACTIVE'`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS verified BOOLEAN NOT NULL DEFAULT FALSE`,
  `ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS kind TEXT NOT NULL DEFAULT 'TEXT'`,
  `ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS media TEXT NOT NULL DEFAULT ''`,
  `ALTER TABLE students ADD COLUMN IF NOT EXISTS avatar TEXT NOT NULL DEFAULT ''`,
  `ALTER TABLE students ADD COLUMN IF NOT EXISTS bio TEXT NOT NULL DEFAULT ''`,
  `ALTER TABLE students ADD COLUMN IF NOT EXISTS manual_teacher BOOLEAN NOT NULL DEFAULT false`,
  `ALTER TABLE students ADD COLUMN IF NOT EXISTS verified BOOLEAN NOT NULL DEFAULT FALSE`,
  `ALTER TABLE teachers ADD COLUMN IF NOT EXISTS verified BOOLEAN NOT NULL DEFAULT FALSE`,
  `ALTER TABLE teachers ADD COLUMN IF NOT EXISTS avatar TEXT NOT NULL DEFAULT ''`,
  `CREATE TABLE IF NOT EXISTS chat_thread_blocks (
    center_id TEXT NOT NULL,
    thread_key TEXT NOT NULL,
    blocked_by_kind TEXT NOT NULL DEFAULT '',
    blocked_by_name TEXT NOT NULL DEFAULT '',
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (center_id, thread_key)
  )`,
  `CREATE TABLE IF NOT EXISTS test_blocks (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    student_id TEXT NOT NULL,
    test_id TEXT NOT NULL,
    reason TEXT NOT NULL DEFAULT '',
    blocked_at_epoch BIGINT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    unblocked_by_name TEXT NOT NULL DEFAULT '',
    unblocked_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS test_pdfs (
    test_id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    file_name TEXT NOT NULL DEFAULT '',
    data_b64 TEXT NOT NULL,
    size_bytes BIGINT NOT NULL DEFAULT 0,
    uploaded_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS journal_unlocks (
    center_id TEXT NOT NULL,
    date TEXT NOT NULL,
    reason TEXT NOT NULL DEFAULT '',
    unlocked_by TEXT NOT NULL DEFAULT '',
    unlocked_at_epoch BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (center_id, date)
  )`,
  `ALTER TABLE journal_unlocks ADD COLUMN IF NOT EXISTS expires_at_epoch BIGINT NOT NULL DEFAULT 0`,
  `CREATE TABLE IF NOT EXISTS journal_unlock_requests (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    date TEXT NOT NULL,
    teacher_uid TEXT NOT NULL DEFAULT '',
    teacher_name TEXT NOT NULL DEFAULT '',
    reason TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL DEFAULT 'PENDING',
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    decided_by TEXT NOT NULL DEFAULT '',
    decided_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS journal_unlock_log (
    id BIGSERIAL PRIMARY KEY,
    center_id TEXT NOT NULL,
    date TEXT NOT NULL,
    action TEXT NOT NULL,
    actor_name TEXT NOT NULL DEFAULT '',
    reason TEXT NOT NULL DEFAULT '',
    at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS plan TEXT NOT NULL DEFAULT 'PRO'`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS max_students BIGINT NOT NULL DEFAULT 500`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS plan_id TEXT NOT NULL DEFAULT ''`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS plan_expires_at_epoch BIGINT NOT NULL DEFAULT 0`,
  `CREATE TABLE IF NOT EXISTS tariff_plans (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    price_uzs BIGINT NOT NULL DEFAULT 0,
    max_students BIGINT NOT NULL DEFAULT 30,
    duration_days BIGINT NOT NULL DEFAULT 0,
    features TEXT NOT NULL DEFAULT '',
    is_free BOOLEAN NOT NULL DEFAULT false,
    active BOOLEAN NOT NULL DEFAULT true,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `INSERT INTO tariff_plans (id, name, price_uzs, max_students, duration_days, features, is_free, active, created_at_epoch, updated_at_epoch)
   SELECT 'tariff_free', 'FREE', 0, 20, 0, 'Bepul tarif', true, true, 0, 0
   WHERE NOT EXISTS (SELECT 1 FROM tariff_plans WHERE is_free = true)`,
  `CREATE TABLE IF NOT EXISTS app_settings (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL DEFAULT '',
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS payment_requests (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    plan_id TEXT NOT NULL,
    plan_name TEXT NOT NULL,
    amount_uzs BIGINT NOT NULL DEFAULT 0,
    reference TEXT NOT NULL DEFAULT '',
    receipt_data TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL DEFAULT 'PENDING',
    decided_at_epoch BIGINT NOT NULL DEFAULT 0,
    created_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE INDEX IF NOT EXISTS payment_requests_center_idx ON payment_requests (center_id, status)`,
  `ALTER TABLE tariff_plans ADD COLUMN IF NOT EXISTS recommended BOOLEAN NOT NULL DEFAULT false`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS render_portal_url TEXT NOT NULL DEFAULT ''`,
  `CREATE TABLE IF NOT EXISTS admin_portals (
    admin_key TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    center_name TEXT NOT NULL DEFAULT '',
    owner_uid TEXT NOT NULL DEFAULT '',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS teachers (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    full_name TEXT NOT NULL DEFAULT '',
    email TEXT NOT NULL DEFAULT '',
    phone TEXT NOT NULL DEFAULT '',
    subject TEXT NOT NULL DEFAULT '',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    portal_login TEXT NOT NULL DEFAULT '',
    portal_code TEXT NOT NULL DEFAULT '',
    invite_key TEXT NOT NULL DEFAULT '',
    last_invite_key TEXT NOT NULL DEFAULT '',
    assigned_group_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    can_manage_students BOOLEAN NOT NULL DEFAULT TRUE,
    can_manage_tests BOOLEAN NOT NULL DEFAULT TRUE,
    can_manage_payments BOOLEAN NOT NULL DEFAULT FALSE,
    salary_percent DOUBLE PRECISION NOT NULL DEFAULT 40.0,
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS study_groups (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    name TEXT NOT NULL DEFAULT '',
    subject TEXT NOT NULL DEFAULT '',
    teacher_name TEXT NOT NULL DEFAULT '',
    schedule_days TEXT NOT NULL DEFAULT '',
    lesson_time TEXT NOT NULL DEFAULT '',
    assigned_teacher_id TEXT NOT NULL DEFAULT '',
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS students (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    full_name TEXT NOT NULL DEFAULT '',
    phone TEXT NOT NULL DEFAULT '',
    parent_phone TEXT NOT NULL DEFAULT '',
    group_id TEXT NOT NULL DEFAULT '',
    group_name TEXT NOT NULL DEFAULT '',
    subject TEXT NOT NULL DEFAULT '',
    enrolled_date TEXT NOT NULL DEFAULT '',
    monthly_fee DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    discount_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    portal_login TEXT NOT NULL DEFAULT '',
    portal_code TEXT NOT NULL DEFAULT '',
    portal_key TEXT NOT NULL DEFAULT '',
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS attendance_records (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    student_id TEXT NOT NULL DEFAULT '',
    group_id TEXT NOT NULL DEFAULT '',
    date TEXT NOT NULL DEFAULT '',
    month_key TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL DEFAULT 'KELDI',
    note TEXT NOT NULL DEFAULT '',
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS homework_records (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    student_id TEXT NOT NULL DEFAULT '',
    group_id TEXT NOT NULL DEFAULT '',
    assigned_date TEXT NOT NULL DEFAULT '',
    title TEXT NOT NULL DEFAULT '',
    content TEXT NOT NULL DEFAULT '',
    completion_status TEXT NOT NULL DEFAULT 'BAJARILDI',
    readiness_score BIGINT NOT NULL DEFAULT 100,
    teacher_comment TEXT NOT NULL DEFAULT '',
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS assessment_tests (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    title TEXT NOT NULL DEFAULT '',
    subject TEXT NOT NULL DEFAULT '',
    group_id TEXT NOT NULL DEFAULT '',
    duration_minutes BIGINT NOT NULL DEFAULT 30,
    question_count BIGINT NOT NULL DEFAULT 0,
    questions_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    anchor_calibrated BOOLEAN NOT NULL DEFAULT FALSE,
    availability_mode TEXT NOT NULL DEFAULT 'DOIMIY',
    window_start_epoch BIGINT NOT NULL DEFAULT 0,
    window_end_epoch BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS test_attempts (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    attempt_key TEXT NOT NULL DEFAULT '',
    test_id TEXT NOT NULL DEFAULT '',
    test_title TEXT NOT NULL DEFAULT '',
    student_id TEXT NOT NULL DEFAULT '',
    group_id TEXT NOT NULL DEFAULT '',
    mode TEXT NOT NULL DEFAULT 'ONLAYN',
    answers_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    correct_count BIGINT NOT NULL DEFAULT 0,
    wrong_count BIGINT NOT NULL DEFAULT 0,
    percentage DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    wrong_questions_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    uncertain_questions_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    rasch_theta DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    rasch_se DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    submitted_at_epoch BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS payment_records (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    student_id TEXT NOT NULL DEFAULT '',
    student_name TEXT NOT NULL DEFAULT '',
    month_key TEXT NOT NULL DEFAULT '',
    monthly_fee DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    discount_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    paid_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    debt_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    payment_date TEXT NOT NULL DEFAULT '',
    payment_type TEXT NOT NULL DEFAULT 'TOLIQ',
    note TEXT NOT NULL DEFAULT '',
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS chat_messages (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    channel TEXT NOT NULL DEFAULT 'center',
    thread_student_id TEXT NOT NULL DEFAULT '',
    sender_kind TEXT NOT NULL DEFAULT '',
    sender_id TEXT NOT NULL DEFAULT '',
    sender_name TEXT NOT NULL DEFAULT '',
    body TEXT NOT NULL DEFAULT '',
    created_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE INDEX IF NOT EXISTS chat_messages_thread_idx ON chat_messages (center_id, channel, thread_student_id, created_at_epoch)`,
  `CREATE TABLE IF NOT EXISTS notification_records (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    owner_uid TEXT NOT NULL DEFAULT '',
    teacher_uid TEXT NOT NULL DEFAULT '',
    member_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
    student_id TEXT NOT NULL DEFAULT '',
    student_name TEXT NOT NULL DEFAULT '',
    type TEXT NOT NULL DEFAULT 'TEST',
    title TEXT NOT NULL DEFAULT '',
    message TEXT NOT NULL DEFAULT '',
    read BOOLEAN NOT NULL DEFAULT FALSE,
    sent_telegram BOOLEAN NOT NULL DEFAULT FALSE,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 1,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS parent_portals (
    portal_key TEXT PRIMARY KEY,
    center_id TEXT NOT NULL DEFAULT '',
    center_name TEXT NOT NULL DEFAULT '',
    student_id TEXT NOT NULL DEFAULT '',
    student_name TEXT NOT NULL DEFAULT '',
    group_name TEXT NOT NULL DEFAULT '',
    subject TEXT NOT NULL DEFAULT '',
    teacher_name TEXT NOT NULL DEFAULT '',
    enrolled_date TEXT NOT NULL DEFAULT '',
    portal_login TEXT NOT NULL DEFAULT '',
    parent_portal_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    overall_rating_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    average_test_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    attendance_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    homework_completion_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    average_readiness_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    rasch_theta DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    has_rasch_theta BOOLEAN NOT NULL DEFAULT FALSE,
    rasch_level_uz TEXT NOT NULL DEFAULT '',
    present_count BIGINT NOT NULL DEFAULT 0,
    absent_count BIGINT NOT NULL DEFAULT 0,
    late_count BIGINT NOT NULL DEFAULT 0,
    excused_count BIGINT NOT NULL DEFAULT 0,
    current_month_due DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    current_month_paid DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    current_month_debt DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    test_scores_history_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    recent_tests_json TEXT NOT NULL DEFAULT '[]',
    recent_attendance_json TEXT NOT NULL DEFAULT '[]',
    recent_homework_json TEXT NOT NULL DEFAULT '[]',
    recent_payments_json TEXT NOT NULL DEFAULT '[]',
    recent_alerts_json TEXT NOT NULL DEFAULT '[]',
    group_rank INTEGER NOT NULL DEFAULT 0,
    group_size INTEGER NOT NULL DEFAULT 0,
    group_top_json TEXT NOT NULL DEFAULT '[]',
    version BIGINT NOT NULL DEFAULT 1,
    created_at_epoch BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS global_announcements (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL DEFAULT '',
    message TEXT NOT NULL DEFAULT '',
    target_plan TEXT NOT NULL DEFAULT 'ALL',
    created_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS super_admin_config (
    id TEXT PRIMARY KEY,
    code_hash TEXT NOT NULL DEFAULT '',
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `ALTER TABLE assessment_tests ADD COLUMN IF NOT EXISTS availability_mode TEXT NOT NULL DEFAULT 'DOIMIY'`,
  `ALTER TABLE assessment_tests ADD COLUMN IF NOT EXISTS window_start_epoch BIGINT NOT NULL DEFAULT 0`,
  `ALTER TABLE assessment_tests ADD COLUMN IF NOT EXISTS window_end_epoch BIGINT NOT NULL DEFAULT 0`,
  `ALTER TABLE assessment_tests ADD COLUMN IF NOT EXISTS assigned_student_ids_json JSONB NOT NULL DEFAULT '[]'::jsonb`,
  `ALTER TABLE parent_portals ADD COLUMN IF NOT EXISTS group_rank INTEGER NOT NULL DEFAULT 0`,
  `ALTER TABLE parent_portals ADD COLUMN IF NOT EXISTS group_size INTEGER NOT NULL DEFAULT 0`,
  `ALTER TABLE parent_portals ADD COLUMN IF NOT EXISTS group_top_json TEXT NOT NULL DEFAULT '[]'`,
  `ALTER TABLE parent_portals ADD COLUMN IF NOT EXISTS center_rank INTEGER NOT NULL DEFAULT 0`,
  `ALTER TABLE parent_portals ADD COLUMN IF NOT EXISTS center_size INTEGER NOT NULL DEFAULT 0`,
  `ALTER TABLE parent_portals ADD COLUMN IF NOT EXISTS center_top_json TEXT NOT NULL DEFAULT '[]'`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS owner_email TEXT NOT NULL DEFAULT ''`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS owner_google_sub TEXT NOT NULL DEFAULT ''`,
  `CREATE TABLE IF NOT EXISTS push_tokens (
    token TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    subject_kind TEXT NOT NULL,
    subject_id TEXT NOT NULL,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE INDEX IF NOT EXISTS push_tokens_center_idx ON push_tokens (center_id)`,
  `CREATE TABLE IF NOT EXISTS push_reminder_log (
    key TEXT PRIMARY KEY,
    sent_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS pending_pushes (
    id BIGSERIAL PRIMARY KEY,
    center_id TEXT NOT NULL,
    student_ids TEXT NOT NULL,
    title TEXT NOT NULL,
    body TEXT NOT NULL,
    kind TEXT NOT NULL DEFAULT '',
    created_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE TABLE IF NOT EXISTS parent_push_optout (
    center_id TEXT NOT NULL,
    student_id TEXT NOT NULL,
    kind TEXT NOT NULL,
    PRIMARY KEY (center_id, student_id, kind)
  )`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS payment_due_day INTEGER NOT NULL DEFAULT 10`,
  `UPDATE tariff_plans SET max_students = 20 WHERE is_free = true AND max_students = 30`,
  `UPDATE centers SET max_students = 20 WHERE plan_id IN (SELECT id FROM tariff_plans WHERE is_free = true) AND max_students = 30`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS keep_forever BOOLEAN NOT NULL DEFAULT FALSE`,
  `ALTER TABLE centers ADD COLUMN IF NOT EXISTS results_reset_epoch BIGINT NOT NULL DEFAULT 0`
];

let schemaReady = false;
async function loadSessionSecret() {
  if (SESSION_SECRET) return;
  const row = (await pool.query("SELECT value FROM app_settings WHERE key = 'session_secret'")).rows[0];
  if (row?.value) {
    SESSION_SECRET = row.value;
    return;
  }
  const fresh = crypto.randomBytes(32).toString('hex');
  await pool.query(
    "INSERT INTO app_settings (key, value, updated_at_epoch) VALUES ('session_secret', $1, $2) ON CONFLICT (key) DO NOTHING",
    [fresh, nowEpoch()]
  );
  const stored = (await pool.query("SELECT value FROM app_settings WHERE key = 'session_secret'")).rows[0];
  SESSION_SECRET = stored?.value || fresh;
}

// Ball jadvali: admin nomlagan katakchalar (ustunlar) va har bir o'quvchining katakdagi bahosi.
const GRADE_SCHEMA_STATEMENTS = [
  `CREATE TABLE IF NOT EXISTS grade_columns (
    id TEXT PRIMARY KEY,
    center_id TEXT NOT NULL,
    name TEXT NOT NULL DEFAULT '',
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
  `CREATE INDEX IF NOT EXISTS grade_columns_center_idx ON grade_columns (center_id)`,
  `CREATE TABLE IF NOT EXISTS grade_scores (
    column_id TEXT NOT NULL,
    student_id TEXT NOT NULL,
    center_id TEXT NOT NULL,
    score DOUBLE PRECISION NOT NULL,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (column_id, student_id)
  )`,
  `CREATE INDEX IF NOT EXISTS grade_scores_center_idx ON grade_scores (center_id)`,
  // HTML testlar javoblar kaliti (0-based indekslar, -1 = noto'g'ri/yo'q). Mijozga yuborilmaydi.
  `CREATE TABLE IF NOT EXISTS html_test_keys (
    test_title TEXT PRIMARY KEY,
    answers_json JSONB NOT NULL,
    updated_at_epoch BIGINT NOT NULL DEFAULT 0
  )`,
];

async function ensureSchema() {
  if (!pool) throw new Error('NEON_DATABASE_URL sozlanmagan.');
  if (schemaReady) return;
  for (const ddl of SCHEMA_STATEMENTS) {
    await pool.query(ddl);
  }
  for (const ddl of GRADE_SCHEMA_STATEMENTS) {
    await pool.query(ddl);
  }
  await loadSessionSecret();
  schemaReady = true;
}

function nowEpoch() {
  return Math.floor(Date.now() / 1000);
}

function sha256Hex(str) {
  return crypto.createHash('sha256').update(String(str), 'utf8').digest('hex');
}

function normalizeLogin(login) {
  return String(login || '').trim().toLowerCase().replace(/\s+/g, '');
}

function normalizeCode(code) {
  return String(code || '').trim().toUpperCase().replace(/\s+/g, '');
}

function normalizeAdminCode(code) {
  return String(code || '').trim().replace(/\s+/g, '');
}

function computePortalKey(login, code) {
  return sha256Hex(`${normalizeLogin(login)}:${normalizeCode(code)}`);
}

function computeAdminKey(code) {
  return sha256Hex(`admin_access:${normalizeAdminCode(code)}`);
}

function computeSuperAdminKey(code) {
  return sha256Hex(`super_admin:${normalizeAdminCode(code)}`);
}

function timingSafeHexEquals(a, b) {
  if (!a || !b || a.length !== b.length) return false;
  return crypto.timingSafeEqual(Buffer.from(a, 'utf8'), Buffer.from(b, 'utf8'));
}

function signToken(payloadObj) {
  if (!SESSION_SECRET) throw new Error('Sessiya kaliti yuklanmagan.');
  const payload = {
    ...payloadObj,
    exp: nowEpoch() + 12 * 3600
  };
  const body = Buffer.from(JSON.stringify(payload), 'utf8').toString('base64url');
  const sig = crypto.createHmac('sha256', SESSION_SECRET).update(body).digest('hex');
  return `${body}.${sig}`;
}

function verifyToken(token) {
  if (!SESSION_SECRET) return null; // kalit yuklanmaguncha hech qanday token qabul qilinmaydi
  if (!token || typeof token !== 'string' || !token.includes('.')) return null;
  const [body, sig] = token.split('.');
  if (!body || !sig) return null;
  const expectedSig = crypto.createHmac('sha256', SESSION_SECRET).update(body).digest('hex');
  if (!timingSafeHexEquals(sig, expectedSig)) return null;
  try {
    const parsed = JSON.parse(Buffer.from(body, 'base64url').toString('utf8'));
    if (!parsed || typeof parsed.exp !== 'number' || parsed.exp < nowEpoch()) return null;
    return parsed;
  } catch {
    return null;
  }
}

function requireRole(...allowedRoles) {
  return (req, res, next) => {
    const authHeader = req.headers.authorization || '';
    const token = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
    const payload = verifyToken(token);
    if (!payload || !allowedRoles.includes(payload.role)) {
      return res.status(401).json({ error: "Kirish ruxsati eskirgan yoki yaroqsiz." });
    }
    req.auth = payload;
    next();
  };
}

function isSafeHttpsUrl(raw) {
  const value = String(raw || '').trim();
  if (!value) return true;
  return /^https:\/\/[^\s]+$/i.test(value);
}

function sanitizeShort(str, maxLen = 120) {
  return String(str || '').trim().slice(0, maxLen);
}

function sanitizeJsonList(raw) {
  if (Array.isArray(raw)) return raw;
  if (typeof raw === 'string') {
    try {
      const p = JSON.parse(raw);
      return Array.isArray(p) ? p : [];
    } catch {
      return [];
    }
  }
  return [];
}

function isAnswerCorrectServer(question, givenRaw) {
  const type = String(question?.type || 'YOPIQ').trim().toUpperCase();
  const given = String(givenRaw || '').trim();
  if (!given) return false;
  if (type === 'OCHIQ') {
    const normalizeNumeric = (v) => {
      const cleaned = v.replace(/\s+/g, '').replace(/,/g, '.');
      const num = Number(cleaned);
      return Number.isFinite(num) ? num : null;
    };
    const normalizeText = (v) => v.toLowerCase().replace(/\s+/g, ' ').trim();
    const expectedRaw = String(question?.correctOption || '');
    const variants = expectedRaw
      .split(/[;|/]/)
      .map((s) => s.trim())
      .filter(Boolean);
    const candidates = variants.length ? variants : [expectedRaw.trim()];
    return candidates.some((expected) => {
      const expNum = normalizeNumeric(expected);
      const givNum = normalizeNumeric(given);
      if (expNum !== null && givNum !== null) {
        return Math.abs(expNum - givNum) <= 0.001;
      }
      return normalizeText(given) === normalizeText(expected);
    });
  }
  const expectedOpt = String(question?.correctOption || 'A').trim().toUpperCase().slice(0, 1);
  return given.toUpperCase().slice(0, 1) === expectedOpt;
}

function estimateSingleAttemptTheta(correctCount, totalCount) {
  const total = Math.max(1, Number(totalCount || 1));
  const rawProp = Math.min(0.97, Math.max(0.03, Number(correctCount || 0) / total));
  const theta = Math.log(rawProp / (1.0 - rawProp));
  const se = 1.0 / Math.sqrt(Math.max(0.25, total * rawProp * (1.0 - rawProp)));
  return {
    theta: Number(theta.toFixed(3)),
    se: Number(se.toFixed(3))
  };
}

function raschLevelFromTheta(theta) {
  if (theta >= 1.5) return 'Oliy daraja (C1/A+)';
  if (theta >= 0.5) return 'Yuqori (B2/A)';
  if (theta >= -0.4) return "O'rta (B1/B)";
  return "Boshlang'ich (A2/C)";
}

function envSuperAdminCode() {
  const raw = String(process.env.SUPER_ADMIN_CODE || '').trim();
  if (!raw || raw === 'SUPER_ADMIN_CODE_DEFAULT_VALUE') return '';
  return raw;
}

const app = express();
app.disable('x-powered-by');
// Render proxy orqasida: haqiqiy mijoz IP'si (X-Forwarded-For ning oxirgi hopi).
app.set('trust proxy', 1);

// Oddiy xotiradagi cheklovchi: bucket bo'yicha vaqt oynasida urinishlar soni.
const rateHits = new Map();
function hitLimit(bucket, max, windowMs) {
  const now = Date.now();
  const recent = (rateHits.get(bucket) || []).filter((t) => now - t < windowMs);
  if (recent.length >= max) {
    rateHits.set(bucket, recent);
    return false;
  }
  recent.push(now);
  rateHits.set(bucket, recent);
  return true;
}
setInterval(() => {
  const now = Date.now();
  for (const [k, v] of rateHits) {
    if (!v.length || now - v[v.length - 1] > 60 * 60 * 1000) rateHits.delete(k);
  }
}, 10 * 60 * 1000).unref();
const LOGIN_WINDOW_MS = 15 * 60 * 1000;
const TOO_MANY = "Juda ko'p urinish. 15 daqiqadan keyin qayta urinib ko'ring.";

// Ustoz yozuvidan kirish kodlarini olib tashlaydi (klientga yuborilmaydi).
function stripTeacherSecrets(row) {
  if (!row) return null;
  const { portal_code, invite_key, last_invite_key, ...safe } = row;
  return safe;
}

// Xavfsizlik sarlavhalari.
function securityHeaders(_req, res, next) {
  res.set({
    'X-Content-Type-Options': 'nosniff',
    'X-Frame-Options': 'DENY',
    'Referrer-Policy': 'strict-origin-when-cross-origin',
    'Strict-Transport-Security': 'max-age=31536000; includeSubDomains',
  });
  next();
}
app.use(cors());
app.use(securityHeaders);
// Test PDF yuklash uchun hajm cheklovi yo'q (300 MB gacha, texnik tashkil etuvchi chegara).
// Qolgan so'rovlar uchun oldingi 1 MB chegarasi saqlanadi.
const PDF_UPLOAD_PATH = '/api/center/tests/pdf';
const PDF_MAX_BYTES = 10 * 1024 * 1024;
const BILLING_REQUEST_PATH = '/api/center/billing/request';
const RECEIPT_MAX_CHARS = 1_400_000;
app.use((req, res, next) => {
  if (req.path === PDF_UPLOAD_PATH || req.path === BILLING_REQUEST_PATH) return express.json({ limit: '16mb' })(req, res, next);
  return express.json({ limit: '1mb' })(req, res, next);
});
// --- Baho jadvali muzlatilishi: o'tgan kunlar Toshkent vaqti bilan har kuni 00:00 da qulflanadi.
// Faqat markaz admini (journal_unlocks) kunni ochib bera oladi. Qoida server tomonida majburiy.
const JOURNAL_WRITE_PATHS = new Set([
  '/api/center/attendance/save', '/api/center/attendance/bulk',
  '/api/center/homework/save', '/api/center/homework/bulk', '/api/center/journal/save',
]);
function tashkentToday() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Tashkent', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
}
// Toshkent 00:00 (UTC+5, DST yo'q) epoch soniyada: berilgan kundan keyingi kunning boshi.
function tashkentNextMidnightEpoch(today) {
  const [y, m, d] = today.split('-').map(Number);
  return Math.floor((Date.UTC(y, m - 1, d + 1) - 5 * 3600 * 1000) / 1000);
}
async function frozenJournalDates(centerId, dates) {
  const today = tashkentToday();
  const past = [...new Set(dates.filter((d) => /^\d{4}-\d{2}-\d{2}$/.test(d) && d < today))];
  if (!past.length) return [];
  const { rows } = await pool.query(
    'SELECT date FROM journal_unlocks WHERE center_id = $1 AND date = ANY($2::text[]) AND expires_at_epoch > $3',
    [centerId, past, nowEpoch()]
  );
  const open = new Set(rows.map((r) => r.date));
  return past.filter((d) => !open.has(d));
}
app.use(async (req, res, next) => {
  if (req.method !== 'POST' || !JOURNAL_WRITE_PATHS.has(req.path)) return next();
  try {
    const b = req.body || {};
    // Body dagi centerId ga ishonilmaydi: token ichidagi markaz ham, body dagi ham tekshiriladi
    const payload = verifyToken((req.headers.authorization || '').replace(/^Bearer /, '').trim());
    const centerIds = [...new Set([String(b.centerId || '').trim(), payload && payload.centerId ? String(payload.centerId) : ''].filter(Boolean))];
    const dates = [b.date, b.assignedDate].map((v) => String(v || '').trim()).filter(Boolean);
    if (!centerIds.length || !dates.length || !pool) return next();
    await ensureSchema();
    let frozen = [];
    for (const centerId of centerIds) {
      frozen = frozen.concat(await frozenJournalDates(centerId, dates));
    }
    frozen = [...new Set(frozen)];
    if (frozen.length) {
      return res.status(423).json({
        error: `${frozen.join(', ')} kuni muzlatilgan. O'zgartirish uchun markaz admini uni ochishi kerak.`,
        frozenDates: frozen,
      });
    }
    next();
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- Javob keshi (Neon trafigini kamaytirish) ---
// Bir xil GET so'rovlar qisqa muddat xotiradan beriladi. Har qanday muvaffaqiyatli yozuv keshni tozalaydi.
const RESPONSE_CACHE_TTL_MS = 15000;
const RESPONSE_CACHE_MAX = 300;
const RESPONSE_CACHE_SKIP = /test-pdf|test-pdf-meta|\/api\/super-admin|\/api\/announcements/;
const responseCache = new Map();
let cacheGeneration = 0; // har bir yozuvda oshadi: yozuvdan oldin boshlangan o'qish keshga yozilmaydi
app.use((req, res, next) => {
  if (req.method !== 'GET' || !req.path.startsWith('/api/') || RESPONSE_CACHE_SKIP.test(req.path)) return next();
  const generationAtStart = cacheGeneration;
  const key = [
    req.originalUrl,
    req.headers.authorization || '',
    req.headers['x-portal-key'] || '',
    req.headers['x-access-key'] || '',
    req.headers['x-center-id'] || '',
    req.headers['x-teacher-uid'] || '',
  ].join('|');
  const hit = responseCache.get(key);
  if (hit && Date.now() - hit.at < RESPONSE_CACHE_TTL_MS) return res.json(hit.body);
  const originalJson = res.json.bind(res);
  res.json = (body) => {
    if (res.statusCode === 200 && generationAtStart === cacheGeneration) {
      if (responseCache.size >= RESPONSE_CACHE_MAX) responseCache.clear();
      responseCache.set(key, { at: Date.now(), body });
    }
    return originalJson(body);
  };
  next();
});
app.use((req, res, next) => {
  if (req.method === 'GET') return next();
  cacheGeneration++;
  responseCache.clear();
  res.on('finish', () => {
    cacheGeneration++;
    responseCache.clear();
  });
  next();
});

app.use(express.static(path.join(__dirname, 'public')));

app.get('/api/health', async (_req, res) => {
  if (!pool) {
    return res.status(503).json({ ok: false, neonConnected: false, message: 'NEON_DATABASE_URL kiritilmagan' });
  }
  try {
    await ensureSchema();
    await pool.query('SELECT 1');
    res.json({ ok: true, neonConnected: true, timestamp: nowEpoch() });
  } catch (err) {
    res.status(500).json({ ok: false, neonConnected: false, message: err.message });
  }
});

// --- SUPER ADMIN ENDPOINTS ---

app.get('/api/super-admin/status', async (_req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  try {
    await ensureSchema();
    if (envSuperAdminCode()) {
      return res.json({ configured: true, source: 'env' });
    }
    const r = await pool.query("SELECT code_hash FROM super_admin_config WHERE id = 'master' LIMIT 1");
    const hasHash = Boolean(r.rows[0]?.code_hash);
    res.json({ configured: hasHash, source: hasHash ? 'cloud' : 'unconfigured' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/super-admin/login', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  if (!hitLimit('sa:' + req.ip, 10, LOGIN_WINDOW_MS)) return res.status(429).json({ error: TOO_MANY });
  try {
    await ensureSchema();
    const code = normalizeAdminCode(req.body?.code);
    const setupFirstTime = Boolean(req.body?.setupFirstTime);
    if (code.length < 6) {
      return res.status(400).json({ error: "Super Admin kaliti kamida 6 ta belgidan iborat bo'lishi kerak." });
    }
    const candidateHash = computeSuperAdminKey(code);
    const envCode = envSuperAdminCode();
    // Diagnostika: kodning o'zi yozilmaydi, faqat holat va uzunlik.
    console.log(`[super-admin login] source=${envCode ? 'env' : 'cloud-or-none'} codeLen=${code.length} setupFirstTime=${setupFirstTime}`);
    if (envCode) {
      const expected = computeSuperAdminKey(envCode);
      if (!timingSafeHexEquals(candidateHash, expected)) {
        console.log(`[super-admin login] result=bad_code_env envLen=${envCode.length} candidateLen=${code.length}`);
        return res.status(401).json({ error: "Kod noto'g'ri: Render'dagi SUPER_ADMIN_CODE qiymati bilan mos kelmadi. Render Environment'dagi qiymatni tekshiring." });
      }
      return res.json({ token: signToken({ role: 'SUPER_ADMIN' }) });
    }

    const r = await pool.query("SELECT code_hash FROM super_admin_config WHERE id = 'master' LIMIT 1");
    const existing = r.rows[0]?.code_hash || '';
    if (existing) {
      if (!timingSafeHexEquals(candidateHash, existing)) {
        console.log('[super-admin login] result=bad_code_cloud');
        return res.status(401).json({ error: "Kod noto'g'ri: Render'da SUPER_ADMIN_CODE o'rnatilmagan, saqlangan master kalit bilan mos kelmadi. Web'da yaratgan kodingizni kiriting yoki SUPER_ADMIN_CODE ni qo'shing." });
      }
      return res.json({ token: signToken({ role: 'SUPER_ADMIN' }) });
    }

    if (!setupFirstTime) {
      return res.status(409).json({
        error: "Super Admin kaliti hali o'rnatilmagan. Birinchi kirishda yangi master kalit yarating."
      });
    }

    await pool.query(
      "INSERT INTO super_admin_config (id, code_hash, updated_at_epoch) VALUES ('master', $1, $2) ON CONFLICT (id) DO NOTHING",
      [candidateHash, nowEpoch()]
    );
    const check = await pool.query("SELECT code_hash FROM super_admin_config WHERE id = 'master' LIMIT 1");
    if (!timingSafeHexEquals(candidateHash, check.rows[0]?.code_hash || '')) {
      return res.status(409).json({ error: "Super Admin kaliti allaqachon o'rnatilgan." });
    }
    res.json({ token: signToken({ role: 'SUPER_ADMIN' }) });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/super-admin/overview', requireRole('SUPER_ADMIN'), async (_req, res) => {
  try {
    await ensureSchema();
    const [centersRes, stuRes, teachRes, grpRes, attRes, payRes, annRes] = await Promise.all([
      pool.query('SELECT * FROM centers ORDER BY created_at_epoch DESC'),
      pool.query('SELECT center_id, COUNT(*)::int AS cnt FROM students GROUP BY center_id'),
      pool.query('SELECT center_id, COUNT(*)::int AS cnt FROM teachers GROUP BY center_id'),
      pool.query('SELECT center_id, COUNT(*)::int AS cnt FROM study_groups GROUP BY center_id'),
      pool.query('SELECT center_id, COUNT(*)::int AS cnt FROM test_attempts GROUP BY center_id'),
      pool.query('SELECT center_id, COALESCE(SUM(paid_amount), 0)::float8 AS paid_sum FROM payment_records GROUP BY center_id'),
      pool.query('SELECT * FROM global_announcements ORDER BY created_at_epoch DESC LIMIT 20')
    ]);

    const toMap = (rows, key = 'cnt') => Object.fromEntries(rows.map((r) => [r.center_id, Number(r[key] || 0)]));
    const stuMap = toMap(stuRes.rows);
    const teachMap = toMap(teachRes.rows);
    const grpMap = toMap(grpRes.rows);
    const attMap = toMap(attRes.rows);
    const revMap = toMap(payRes.rows, 'paid_sum');

    const centers = centersRes.rows.map((c) => ({
      center: {
        id: c.id,
        name: c.name,
        ownerUid: c.owner_uid,
        status: c.status || 'ACTIVE',
        plan: c.plan || 'PRO',
        maxStudents: Number(c.max_students || 500),
        renderPortalUrl: c.render_portal_url || '',
        latestAppVersionCode: Number(c.latest_app_version_code || 0),
        latestAppVersionName: c.latest_app_version_name || '',
        updateDownloadUrl: c.update_download_url || '',
        githubUpdateRepo: c.github_update_repo || 'itkoders/Yangi-ilovam-',
        createdAtEpoch: Number(c.created_at_epoch || 0),
        verified: !!c.verified,
        keepForever: !!c.keep_forever,
        planId: c.plan_id || ''
      },
      studentCount: stuMap[c.id] || 0,
      teacherCount: teachMap[c.id] || 0,
      groupCount: grpMap[c.id] || 0,
      attemptCount: attMap[c.id] || 0,
      collectedRevenue: revMap[c.id] || 0
    }));

    const stats = {
      totalCenters: centers.length,
      activeCenters: centers.filter((x) => x.center.status.toUpperCase() !== 'SUSPENDED').length,
      suspendedCenters: centers.filter((x) => x.center.status.toUpperCase() === 'SUSPENDED').length,
      totalStudents: centers.reduce((s, x) => s + x.studentCount, 0),
      totalTeachers: centers.reduce((s, x) => s + x.teacherCount, 0),
      totalAttempts: centers.reduce((s, x) => s + x.attemptCount, 0),
      totalRevenue: centers.reduce((s, x) => s + x.collectedRevenue, 0)
    };

    res.json({ stats, centers, announcements: annRes.rows });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Tarif (tariff_plans) ni topadi: faqat faol tarif qaytadi.
async function resolveTariff(planId) {
  if (!planId) return null;
  const r = await pool.query('SELECT id, name, max_students FROM tariff_plans WHERE id = $1 AND active = true LIMIT 1', [planId]);
  return r.rows[0] || null;
}

app.post('/api/super-admin/centers', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const name = sanitizeShort(req.body?.name, 120);
    const adminCode = normalizeAdminCode(req.body?.adminCode);
    const planId = sanitizeShort(req.body?.planId, 64);
    const tariff = await resolveTariff(planId);
    if (planId && !tariff) return res.status(400).json({ error: "Tarif topilmadi yoki faol emas." });
    const plan = tariff ? String(tariff.name).toUpperCase().slice(0, 24) : (sanitizeShort(req.body?.plan || 'PRO', 24).toUpperCase() || 'PRO');
    const maxStudents = Math.min(100000, Math.max(10, Number(req.body?.maxStudents || (tariff ? tariff.max_students : 500))));
    const renderPortalUrl = sanitizeShort(req.body?.renderPortalUrl, 300);

    if (!name) return res.status(400).json({ error: 'Markaz nomini kiriting.' });
    if (adminCode.length < 6) return res.status(400).json({ error: "Admin kodi kamida 6 ta belgidan iborat bo'lishi kerak." });
    if (!isSafeHttpsUrl(renderPortalUrl)) return res.status(400).json({ error: "Render URL https:// bilan boshlanishi kerak." });

    const centerId = `ctr_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const ownerUid = `admin_${centerId}`;
    const adminKey = computeAdminKey(adminCode);
    const now = nowEpoch();
    const membersJson = JSON.stringify([ownerUid]);

    await pool.query(
      `INSERT INTO centers (
        id, owner_uid, name, member_uids, admin_uids, admin_code_hash, last_admin_key,
        test_weight, attendance_weight, homework_weight, parent_portal_enabled,
        status, plan, max_students, render_portal_url, version, created_at_epoch, updated_at_epoch
      ) VALUES (
        $1, $2, $3, $4::jsonb, $5::jsonb, $6, $7,
        50, 25, 25, TRUE, 'ACTIVE', $8, $9, $10, 1, $11, $11
      )`,
      [centerId, ownerUid, name, membersJson, membersJson, adminKey, adminKey, plan, maxStudents, renderPortalUrl, now]
    );
    await pool.query(
      `INSERT INTO admin_portals (
        admin_key, center_id, center_name, owner_uid, active, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, TRUE, 1, $5, $5)`,
      [adminKey, centerId, name, ownerUid, now]
    );
    if (tariff) await pool.query('UPDATE centers SET plan_id = $2 WHERE id = $1', [centerId, tariff.id]);
    res.json({ id: centerId, name });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.patch('/api/super-admin/centers/:id', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const centerId = sanitizeShort(req.params.id, 64);
    const status = String(req.body?.status || 'ACTIVE').toUpperCase() === 'SUSPENDED' ? 'SUSPENDED' : 'ACTIVE';
    const planId = sanitizeShort(req.body?.planId, 64);
    const tariff = await resolveTariff(planId);
    if (planId && !tariff) return res.status(400).json({ error: "Tarif topilmadi yoki faol emas." });
    const plan = tariff ? String(tariff.name).toUpperCase().slice(0, 24) : (sanitizeShort(req.body?.plan || 'PRO', 24).toUpperCase() || 'PRO');
    const maxStudents = Math.min(100000, Math.max(10, Number(req.body?.maxStudents || (tariff ? tariff.max_students : 500))));
    const renderPortalUrl = sanitizeShort(req.body?.renderPortalUrl, 300);
    const latestVerCode = Math.min(1000000, Math.max(0, Number(req.body?.latestVersionCode || 0)));
    const latestVerName = sanitizeShort(req.body?.latestVersionName, 32);
    const updateDownloadUrl = sanitizeShort(req.body?.updateDownloadUrl, 300);
    const githubRepo = sanitizeShort(req.body?.githubRepo, 120);

    if (!isSafeHttpsUrl(renderPortalUrl) || !isSafeHttpsUrl(updateDownloadUrl)) {
      return res.status(400).json({ error: "URL lar https:// bilan boshlanishi shart." });
    }

    await pool.query(
      `UPDATE centers SET
        status = $1, plan = $2, max_students = $3, render_portal_url = $4,
        latest_app_version_code = $5, latest_app_version_name = $6,
        update_download_url = $7, github_update_repo = $8,
        version = version + 1, updated_at_epoch = $9
      WHERE id = $10`,
      [status, plan, maxStudents, renderPortalUrl, latestVerCode, latestVerName, updateDownloadUrl, githubRepo, nowEpoch(), centerId]
    );
    // planId yuborilgan bo'lsa tarif bog'lanishi ham yangilanadi (bo'sh bo'lsa tozalanadi)
    if (req.body?.planId !== undefined) await pool.query('UPDATE centers SET plan_id = $2 WHERE id = $1', [centerId, tariff ? tariff.id : '']);
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super admin: markazga ko'k tasdiqlash belgisi (galichka) qo'yish yoki olib tashlash.
app.post('/api/super-admin/centers/:id/verify', requireRole('SUPER_ADMIN'), async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  try {
    await ensureSchema();
    const verified = req.body?.verified === true;
    const r = await pool.query('UPDATE centers SET verified = $2 WHERE id = $1 RETURNING id, verified', [req.params.id, verified]);
    if (!r.rows[0]) return res.status(404).json({ error: 'Markaz topilmadi.' });
    res.json({ ok: true, centerId: r.rows[0].id, verified: r.rows[0].verified });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/super-admin/centers/:id/reset-key', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const centerId = sanitizeShort(req.params.id, 64);
    const nextCode = normalizeAdminCode(req.body?.newAdminCode);
    if (nextCode.length < 6) {
      return res.status(400).json({ error: "Yangi Admin kodi kamida 6 ta belgidan iborat bo'lishi kerak." });
    }
    const centerRow = (await pool.query('SELECT name, owner_uid FROM centers WHERE id = $1 LIMIT 1', [centerId])).rows[0];
    if (!centerRow) return res.status(404).json({ error: 'Markaz topilmadi.' });

    const newKey = computeAdminKey(nextCode);
    const now = nowEpoch();
    await pool.query('DELETE FROM admin_portals WHERE center_id = $1', [centerId]);
    await pool.query(
      `INSERT INTO admin_portals (admin_key, center_id, center_name, owner_uid, active, version, created_at_epoch, updated_at_epoch)
       VALUES ($1, $2, $3, $4, TRUE, 1, $5, $5)`,
      [newKey, centerId, centerRow.name, centerRow.owner_uid || `admin_${centerId}`, now]
    );
    await pool.query(
      'UPDATE centers SET admin_code_hash = $1, last_admin_key = $1, version = version + 1, updated_at_epoch = $2 WHERE id = $3',
      [newKey, now, centerId]
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/super-admin/broadcast', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const title = sanitizeShort(req.body?.title, 160);
    const message = sanitizeShort(req.body?.message, 800);
    const targetPlan = sanitizeShort(req.body?.targetPlan || 'ALL', 24).toUpperCase() || 'ALL';
    if (!title || !message) return res.status(400).json({ error: "Sarlavha va matnni kiriting." });

    const now = nowEpoch();
    const id = `gann_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    await pool.query(
      'INSERT INTO global_announcements (id, title, message, target_plan, created_at_epoch) VALUES ($1, $2, $3, $4, $5)',
      [id, title, message, targetPlan, now]
    );

    const notifyCenters = req.body?.alsoNotifyCenters !== false;
    const activeCenters = notifyCenters
      ? (await pool.query("SELECT id, owner_uid, member_uids FROM centers WHERE status <> 'SUSPENDED'")).rows
      : [];
    for (const c of activeCenters.slice(0, 50)) {
      const nid = `ntf_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
      await pool.query(
        `INSERT INTO notification_records (
          id, center_id, owner_uid, teacher_uid, member_uids, student_id, student_name,
          type, title, message, read, sent_telegram, created_at_epoch, version, updated_at_epoch
        ) VALUES ($1, $2, $3, $3, $4::jsonb, '', 'TA''LIM NAZORATI Boshqaruvi', 'DAVOMAT', $5, $6, FALSE, FALSE, $7, 1, $7)`,
        [nid, c.id, c.owner_uid || `admin_${c.id}`, JSON.stringify(sanitizeJsonList(c.member_uids)), `🌐 Global e'lon: ${title}`, message, now]
      );
    }
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'qituvchi sessiyasini tiklash: markaz va o'qituvchi uid'i mos kelsa qator qaytariladi
app.post('/api/center/teacher-session', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const centerId = sanitizeShort(req.body?.centerId, 64);
  const teacherUid = sanitizeShort(req.body?.teacherUid, 128);
  // Bir xil IP (maktab tarmog'i) dagi ko'p o'qituvchilar bir-biriga xalaqit bermasligi uchun
  // limit o'qituvchi hisobi bo'yicha qo'yiladi, IP bo'yicha emas.
  if (!hitLimit('tsess:' + centerId + ':' + teacherUid, 60, LOGIN_WINDOW_MS)) return res.status(429).json({ error: TOO_MANY });
  if (!centerId || !teacherUid) return res.status(400).json({ error: "Markaz va o'qituvchi ID kerak." });
  try {
    await ensureSchema();
    const r = await pool.query(
      'SELECT * FROM teachers WHERE center_id = $1 AND teacher_uid = $2 LIMIT 1',
      [centerId, teacherUid]
    );
    const row = r.rows[0];
    // Ilova har ishga tushganda yangi 12 soatlik token oladi (dashboard uchun)
    const token = row && row.active !== false
      ? signToken({ role: 'TEACHER', centerId, teacherId: row.id, teacherUid, displayName: row.full_name || "O'qituvchi" })
      : '';
    res.json({ row: stripTeacherSecrets(row), token });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// OTA: barcha markazlarga yangi ilova versiyasi e'lon qilish (faqat Super Admin)
app.post('/api/super-admin/ota', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const verCode = Math.min(1000000, Math.max(0, Number(req.body?.latestVersionCode || 0)));
    const verName = sanitizeShort(req.body?.latestVersionName, 32);
    const downloadUrl = sanitizeShort(req.body?.downloadUrl, 300);
    const notes = sanitizeShort(req.body?.updateNotes, 500);
    const githubRepo = sanitizeShort(req.body?.githubRepo, 120);
    const renderPortalUrl = sanitizeShort(req.body?.renderPortalUrl, 300);
    if (downloadUrl && !isSafeHttpsUrl(downloadUrl)) return res.status(400).json({ error: "APK havolasi https:// bilan boshlanishi kerak." });
    if (renderPortalUrl && !isSafeHttpsUrl(renderPortalUrl)) return res.status(400).json({ error: "Render portal havolasi https:// bilan boshlanishi kerak." });
    const r = await pool.query(
      `UPDATE centers SET
        latest_app_version_code = CASE WHEN $1::bigint > 0 THEN $1::bigint ELSE latest_app_version_code END,
        latest_app_version_name = CASE WHEN $2::text <> '' THEN $2::text ELSE latest_app_version_name END,
        update_download_url = CASE WHEN $3::text <> '' THEN $3::text ELSE update_download_url END,
        update_notes = CASE WHEN $4::text <> '' THEN $4::text ELSE update_notes END,
        github_update_repo = CASE WHEN $5::text <> '' THEN $5::text ELSE github_update_repo END,
        render_portal_url = CASE WHEN $6::text <> '' THEN $6::text ELSE render_portal_url END,
        version = version + 1,
        updated_at_epoch = $7::bigint`,
      [verCode, verName, downloadUrl, notes, githubRepo, renderPortalUrl, nowEpoch()]
    );
    res.json({ updated: r.rowCount || 0 });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Oxirgi global e'lonlar (hamma markazlar uchun o'qish; maxfiy ma'lumot yo'q)
app.get('/api/announcements/latest', async (_req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  try {
    await ensureSchema();
    const r = await pool.query('SELECT id, title, message, target_plan, created_at_epoch FROM global_announcements ORDER BY created_at_epoch DESC LIMIT 10');
    res.json({ rows: r.rows });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- CENTER ADMIN / TEACHER ENDPOINTS ---

// --- ADMIN O'QISH (markaz ma'lumotlari) ---
// Faqat ruxsat etilgan jadvallar; har doim markaz bo'yicha filtrlanadi.
const READ_TABLES = {
  centers: 'name ASC',
  teachers: 'full_name ASC',
  study_groups: 'name ASC',
  students: 'full_name ASC',
  attendance_records: 'date DESC',
  homework_records: 'assigned_date DESC',
  assessment_tests: 'created_at_epoch DESC',
  test_attempts: 'submitted_at_epoch DESC',
  payment_records: 'payment_date DESC',
  notification_records: 'created_at_epoch DESC'
};

app.get('/api/center/read/:table', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const table = String(req.params.table || '');
  if (!Object.prototype.hasOwnProperty.call(READ_TABLES, table)) {
    return res.status(404).json({ error: "Noma'lum jadval." });
  }
  const centerId = String(req.query.centerId || '').trim();
  const adminKey = String(req.get('x-access-key') || '').trim();
  if (!centerId || !/^[a-f0-9]{64}$/.test(adminKey)) {
    return res.status(401).json({ error: "Kirish ruxsati yo'q." });
  }
  try {
    await ensureSchema();
    const allowed = (await pool.query(
      `SELECT id FROM centers WHERE id = $1 AND (
         admin_code_hash = $2 OR EXISTS (
           SELECT 1 FROM admin_portals WHERE admin_key = $2 AND center_id = $1 AND active = TRUE
         ))
       LIMIT 1`,
      [centerId, adminKey]
    )).rows[0];
    if (!allowed) return res.status(401).json({ error: "Kirish ruxsati yo'q." });

    const sql = table === 'centers'
      ? `SELECT * FROM centers WHERE id = $1 ORDER BY ${READ_TABLES[table]}`
      : `SELECT * FROM ${table} WHERE center_id = $1 ORDER BY ${READ_TABLES[table]}`;
    const rows = (await pool.query(sql, [centerId])).rows;
    res.json({ rows });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: davomat ---
const ATTENDANCE_STATUSES = new Set(['KELDI', 'KELMADI', 'KECHIKDI', 'SABABLI']);

async function requireAdminCenter(req, centerId) {
  const adminKey = String(req.get('x-access-key') || '').trim();
  if (!centerId || !/^[a-f0-9]{64}$/.test(adminKey)) return null;
  const row = (await pool.query(
    `SELECT id, name, owner_uid, member_uids FROM centers WHERE id = $1 AND (
       admin_code_hash = $2 OR EXISTS (
         SELECT 1 FROM admin_portals WHERE admin_key = $2 AND center_id = $1 AND active = TRUE
       )) LIMIT 1`,
    [centerId, adminKey]
  )).rows[0];
  return row || null;
}

app.post('/api/center/attendance/save', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const studentId = String(b.studentId || '').trim();
  const groupId = String(b.groupId || '').trim();
  const date = String(b.date || '').trim();
  const status = String(b.status || '').trim().toUpperCase();
  const note = String(b.note || '').trim().slice(0, 300);
  const version = Math.max(1, Number(b.version || 1));
  if (!studentId || !/^\d{4}-\d{2}-\d{2}$/.test(date) || !ATTENDANCE_STATUSES.has(status)) {
    return res.status(400).json({ error: "Davomat ma'lumoti noto'g'ri." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    const student = (await pool.query('SELECT id FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [studentId, centerId])).rows[0];
    if (!student) return res.status(404).json({ error: "Talaba topilmadi." });
    if (teacherUid && !(await ownStudentIds(centerId, [studentId], teacherUid)).has(studentId)) return res.status(403).json({ error: "Bu o'quvchi sizning guruhingizda emas." });

    const docId = `${studentId}_${date.replace(/-/g, '')}`;
    const monthKey = date.slice(0, 7);
    const now = nowEpoch();
    const uid = center.owner_uid || `admin_${centerId}`;
    const members = [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, uid].filter(Boolean))].slice(0, 50);
    await pool.query(
      `INSERT INTO attendance_records (
        id, center_id, owner_uid, teacher_uid, member_uids, student_id, group_id,
        date, month_key, status, note, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11,$12,$13,$13)
      ON CONFLICT (id) DO UPDATE SET
        status = EXCLUDED.status, note = EXCLUDED.note,
        version = EXCLUDED.version, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [docId, centerId, center.owner_uid || '', uid, JSON.stringify(members), studentId, groupId,
        date, monthKey, status, note, version, now]
    );
    res.json({ ok: true, id: docId });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: talabalar ---
// O'qituvchi yoki admin: o'quvchi qo'shadi/tahrirlaydi (x-center-id + x-teacher-uid yoki admin kaliti).
// O'qituvchi faqat o'z sinfiga va o'z o'quvchisiga tegishi mumkin; teacher_uid serverda majburan belgilanadi.
app.post('/api/center/students/save-staff', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const b = req.body || {};
    const centerId = req.chatUser.centerId;
    const isTeacher = req.chatUser.kind === 'TEACHER';
    const id = sanitizeShort(b.id, 64);
    const fullName = String(b.fullName || '').trim().slice(0, 120);
    const portalLogin = normalizeLogin(b.portalLogin).slice(0, 64);
    const portalCode = normalizeCode(b.portalCode).slice(0, 32);
    if (!id || !fullName || !portalLogin || !portalCode) {
      return res.status(400).json({ error: "O'quvchi ma'lumotlari to'liq emas." });
    }
    const center = (await pool.query('SELECT owner_uid, member_uids FROM centers WHERE id = $1 LIMIT 1', [centerId])).rows[0];
    if (!center) return res.status(404).json({ error: 'Markaz topilmadi.' });

    const groupId = sanitizeShort(b.groupId, 64);
    let groupName = String(b.groupName || '').slice(0, 120);
    if (groupId) {
      const g = (await pool.query(
        'SELECT name, teacher_uid FROM study_groups WHERE id = $1 AND center_id = $2 LIMIT 1',
        [groupId, centerId]
      )).rows[0];
      if (!g) return res.status(404).json({ error: 'Sinf topilmadi.' });
      if (isTeacher && g.teacher_uid !== req.chatUser.teacherUid) {
        return res.status(403).json({ error: "Bu sinf sizga biriktirilmagan." });
      }
      groupName = g.name;
    }

    const existing = (await pool.query('SELECT center_id, teacher_uid FROM students WHERE id = $1 LIMIT 1', [id])).rows[0];
    if (existing && existing.center_id !== centerId) return res.status(403).json({ error: "Ruxsat yo'q." });
    if (existing && isTeacher && existing.teacher_uid !== req.chatUser.teacherUid) {
      return res.status(403).json({ error: "Bu o'quvchi boshqa o'qituvchiga tegishli." });
    }

    const teacherUid = isTeacher
      ? req.chatUser.teacherUid
      : (String(b.teacherUid || '').trim() || center.owner_uid || `admin_${centerId}`);
    const members = [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, teacherUid].filter(Boolean))].slice(0, 50);
    const portalKey = computePortalKey(portalLogin, portalCode);
    const version = Math.max(1, Number(b.version || 1));
    const now = nowEpoch();

    await pool.query(
      `INSERT INTO students (
        id, center_id, owner_uid, teacher_uid, member_uids, full_name, phone, parent_phone,
        group_id, group_name, subject, enrolled_date, monthly_fee, discount_percent,
        portal_login, portal_code, portal_key, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$19)
      ON CONFLICT (id) DO UPDATE SET
        teacher_uid = EXCLUDED.teacher_uid, member_uids = EXCLUDED.member_uids,
        full_name = EXCLUDED.full_name, phone = EXCLUDED.phone, parent_phone = EXCLUDED.parent_phone,
        group_id = EXCLUDED.group_id, group_name = EXCLUDED.group_name, subject = EXCLUDED.subject,
        enrolled_date = EXCLUDED.enrolled_date, monthly_fee = EXCLUDED.monthly_fee,
        discount_percent = EXCLUDED.discount_percent, portal_login = EXCLUDED.portal_login,
        portal_code = EXCLUDED.portal_code, portal_key = EXCLUDED.portal_key,
        version = EXCLUDED.version, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [
        id, centerId, center.owner_uid || '', teacherUid, JSON.stringify(members),
        fullName, String(b.phone || '').trim().slice(0, 40), String(b.parentPhone || '').trim().slice(0, 40),
        groupId, groupName,
        String(b.subject || 'Umumiy').trim().slice(0, 100), String(b.enrolledDate || '').trim().slice(0, 32),
        Math.max(0, Number(b.monthlyFee || 0)), Math.min(100, Math.max(0, Number(b.discountPercent || 0))),
        portalLogin, portalCode, portalKey, version, now
      ]
    );
    res.json({ ok: true, id, teacherUid, portalKey });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/students/save', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const id = String(b.id || '').trim();
  const fullName = String(b.fullName || '').trim().slice(0, 120);
  const portalLogin = normalizeLogin(b.portalLogin).slice(0, 64);
  const portalCode = normalizeCode(b.portalCode).slice(0, 32);
  if (!id || !fullName || !portalLogin || !portalCode) {
    return res.status(400).json({ error: "Talaba ma'lumotlari to'liq emas." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    if (await idBelongsToOtherCenter('students', String(b.id || '').trim(), centerId)) return res.status(403).json({ error: "Bu yozuv boshqa markazga tegishli." });
    const center = access.center;
    const teacherUid = access.teacherUid;

    if (teacherUid) {
      const row = (await pool.query('SELECT teacher_uid FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [id, centerId])).rows[0];
      if (row && row.teacher_uid !== teacherUid) return res.status(403).json({ error: "Bu yozuv sizga tegishli emas." });
    }
    const studentTeacherUid = teacherUid || String(b.teacherUid || '').trim() || center.owner_uid || `admin_${centerId}`;
    const members = [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, studentTeacherUid].filter(Boolean))].slice(0, 50);
    const portalKey = computePortalKey(portalLogin, portalCode);
    const version = Math.max(1, Number(b.version || 1));
    const now = nowEpoch();
    const oldKey = String(b.oldPortalKey || '').trim();

    await pool.query(
      `INSERT INTO students (
        id, center_id, owner_uid, teacher_uid, member_uids, full_name, phone, parent_phone,
        group_id, group_name, subject, enrolled_date, monthly_fee, discount_percent,
        portal_login, portal_code, portal_key, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$19)
      ON CONFLICT (id) DO UPDATE SET
        teacher_uid = CASE WHEN students.group_id = EXCLUDED.group_id AND students.teacher_uid <> ''
          THEN students.teacher_uid ELSE EXCLUDED.teacher_uid END,
        manual_teacher = CASE WHEN students.group_id = EXCLUDED.group_id THEN students.manual_teacher ELSE false END,
        member_uids = EXCLUDED.member_uids,
        full_name = EXCLUDED.full_name, phone = EXCLUDED.phone, parent_phone = EXCLUDED.parent_phone,
        group_id = EXCLUDED.group_id, group_name = EXCLUDED.group_name, subject = EXCLUDED.subject,
        enrolled_date = EXCLUDED.enrolled_date, monthly_fee = EXCLUDED.monthly_fee,
        discount_percent = EXCLUDED.discount_percent, portal_login = EXCLUDED.portal_login,
        portal_code = EXCLUDED.portal_code, portal_key = EXCLUDED.portal_key,
        version = EXCLUDED.version, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [
        id, centerId, center.owner_uid || '', studentTeacherUid, JSON.stringify(members),
        fullName, String(b.phone || '').trim().slice(0, 40), String(b.parentPhone || '').trim().slice(0, 40),
        String(b.groupId || '').slice(0, 64), String(b.groupName || '').slice(0, 120),
        String(b.subject || 'Umumiy').trim().slice(0, 100), String(b.enrolledDate || '').trim().slice(0, 32),
        Math.max(0, Number(b.monthlyFee || 0)), Math.min(100, Math.max(0, Number(b.discountPercent || 0))),
        portalLogin, portalCode, portalKey, version, now
      ]
    );
    if (oldKey && oldKey !== portalKey && /^[a-f0-9]{64}$/.test(oldKey)) {
      await pool.query('DELETE FROM parent_portals WHERE portal_key = $1', [oldKey]).catch(() => {});
    }
    res.json({ ok: true, id, portalKey });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/students/delete', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const studentId = String(b.studentId || '').trim();
  const portalKey = String(b.portalKey || '').trim();
  if (!studentId) return res.status(400).json({ error: "Talaba ID kerak." });
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    if (teacherUid && !(await ownStudentIds(centerId, [studentId], teacherUid)).has(studentId)) return res.status(403).json({ error: "Bu o'quvchi sizning guruhingizda emas." });
    await pool.query('DELETE FROM students WHERE id = $1 AND center_id = $2', [studentId, centerId]);
    if (/^[a-f0-9]{64}$/.test(portalKey)) {
      await pool.query('DELETE FROM parent_portals WHERE portal_key = $1', [portalKey]).catch(() => {});
    }
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: guruhlar ---
app.post('/api/center/groups/save', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const id = String(b.id || '').trim();
  const name = String(b.name || '').trim().slice(0, 100);
  if (!id || !name) return res.status(400).json({ error: "Guruh nomini kiriting." });
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    if (await idBelongsToOtherCenter('study_groups', String(b.id || '').trim(), centerId)) return res.status(403).json({ error: "Bu yozuv boshqa markazga tegishli." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    if (teacherUid) {
      const row = (await pool.query('SELECT teacher_uid FROM study_groups WHERE id = $1 AND center_id = $2 LIMIT 1', [id, centerId])).rows[0];
      if (row && row.teacher_uid !== teacherUid) return res.status(403).json({ error: "Bu yozuv sizga tegishli emas." });
    }
    const groupTeacherUid = teacherUid || String(b.teacherUid || '').trim() || center.owner_uid || `admin_${centerId}`;
    const members = [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, groupTeacherUid].filter(Boolean))].slice(0, 50);
    const version = Math.max(1, Number(b.version || 1));
    const now = nowEpoch();
    await pool.query(
      `INSERT INTO study_groups (
        id, center_id, owner_uid, teacher_uid, member_uids, name, subject,
        teacher_name, schedule_days, lesson_time, assigned_teacher_id,
        version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11,$12,$13,$13)
      ON CONFLICT (id) DO UPDATE SET
        teacher_uid = EXCLUDED.teacher_uid, member_uids = EXCLUDED.member_uids,
        name = EXCLUDED.name, subject = EXCLUDED.subject, teacher_name = EXCLUDED.teacher_name,
        schedule_days = EXCLUDED.schedule_days, lesson_time = EXCLUDED.lesson_time,
        assigned_teacher_id = EXCLUDED.assigned_teacher_id,
        version = EXCLUDED.version, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [
        id, centerId, center.owner_uid || '', groupTeacherUid, JSON.stringify(members), name,
        String(b.subject || '').trim().slice(0, 100), String(b.teacherName || '').trim().slice(0, 120),
        String(b.scheduleDays || '').trim().slice(0, 100), String(b.lessonTime || '').trim().slice(0, 50),
        String(b.assignedTeacherId || '').slice(0, 64), version, now
      ]
    );
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/groups/delete', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const groupId = String(b.groupId || '').trim();
  if (!groupId) return res.status(400).json({ error: "Guruh ID kerak." });
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    if (teacherUid) {
      const row = (await pool.query('SELECT teacher_uid FROM study_groups WHERE id = $1 AND center_id = $2 LIMIT 1', [groupId, centerId])).rows[0];
      if (row && row.teacher_uid !== teacherUid) return res.status(403).json({ error: "Bu yozuv sizga tegishli emas." });
    }
    const now = nowEpoch();
    await pool.query(
      "UPDATE students SET group_id = '', group_name = 'Guruhsiz', updated_at_epoch = $1 WHERE center_id = $2 AND group_id = $3",
      [now, centerId, groupId]
    );
    await pool.query('DELETE FROM study_groups WHERE id = $1 AND center_id = $2', [groupId, centerId]);
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: o'tkazish, to'lov, bildirishnoma ---
app.post('/api/center/students/transfer', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const studentId = String(b.studentId || '').trim();
  if (!studentId) return res.status(400).json({ error: "Talaba ID kerak." });
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    if (teacherUid && !(await ownStudentIds(centerId, [studentId], teacherUid)).has(studentId)) return res.status(403).json({ error: "Bu o'quvchi sizning guruhingizda emas." });
    const assignTeacher = access.teacherUid ? access.teacherUid : (String(b.teacherUid || '').trim() || center.owner_uid || `admin_${centerId}`);
    const members = [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, teacherUid].filter(Boolean))].slice(0, 50);
    await pool.query(
      `UPDATE students SET group_id = $1, group_name = $2, subject = $3, teacher_uid = $4,
         member_uids = $5::jsonb, version = $6, updated_at_epoch = $7
       WHERE id = $8 AND center_id = $9`,
      [String(b.groupId || '').slice(0, 64), String(b.groupName || '').slice(0, 120),
        String(b.subject || 'Umumiy').slice(0, 100), assignTeacher, JSON.stringify(members),
        Math.max(1, Number(b.version || 1)), nowEpoch(), studentId, centerId]
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/payments/record-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const studentId = String(b.studentId || '').trim();
  const monthKey = String(b.monthKey || '').trim();
  if (!studentId || !/^\d{4}-\d{2}$/.test(monthKey)) {
    return res.status(400).json({ error: "To'lov ma'lumoti noto'g'ri." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    if (teacherUid) {
      const t = (await pool.query('SELECT can_manage_payments FROM teachers WHERE center_id = $1 AND teacher_uid = $2 AND active = TRUE LIMIT 1', [centerId, teacherUid])).rows[0];
      if (!t || !t.can_manage_payments) return res.status(403).json({ error: "To'lov qabul qilish ruxsati yo'q." });
      if (!(await ownStudentIds(centerId, [studentId], teacherUid)).has(studentId)) return res.status(403).json({ error: "Bu o'quvchi sizning guruhingizda emas." });
    }
    const id = crypto.randomUUID().replace(/-/g, '').slice(0, 20);
    const uid = center.owner_uid || `admin_${centerId}`;
    const members = [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, uid].filter(Boolean))].slice(0, 50);
    await pool.query(
      `INSERT INTO payment_records (
        id, center_id, owner_uid, teacher_uid, member_uids, student_id, student_name,
        month_key, monthly_fee, discount_amount, paid_amount, debt_amount,
        payment_date, payment_type, note, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,1,$16,$16)`,
      [id, centerId, center.owner_uid || '', uid, JSON.stringify(members), studentId,
        String(b.studentName || '').slice(0, 120), monthKey,
        Math.max(0, Number(b.monthlyFee || 0)), Math.max(0, Number(b.discountAmount || 0)),
        Math.max(0, Number(b.paidAmount || 0)), Math.max(0, Number(b.debtAmount || 0)),
        String(b.paymentDate || '').slice(0, 32), String(b.paymentType || 'CASH').slice(0, 32),
        String(b.note || '').trim().slice(0, 300), nowEpoch()]
    );
    // Ota-onaga darhol: to'lov qabul qilindi
    const paidSum = Math.max(0, Number(b.paidAmount || 0));
    if (studentId && paidSum > 0) {
      pushToStudentParents(centerId, [studentId], "To'lov qabul qilindi",
        `${String(b.studentName || '').slice(0, 120)}: ${paidSum.toLocaleString('en-US')} so'm qabul qilindi.`, 'payment');
    }
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/notifications/create', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    if (teacherUid) {
      const sid = String(b.studentId || '').trim();
      if (!sid || !(await ownStudentIds(centerId, [sid], teacherUid)).has(sid)) return res.status(403).json({ error: "Bu o'quvchi sizning guruhingizda emas." });
    }
    const id = crypto.randomUUID().replace(/-/g, '').slice(0, 20);
    const uid = center.owner_uid || `admin_${centerId}`;
    const members = [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, uid].filter(Boolean))].slice(0, 50);
    await pool.query(
      `INSERT INTO notification_records (
        id, center_id, owner_uid, teacher_uid, member_uids, student_id, student_name,
        type, title, message, read, sent_telegram, created_at_epoch, version, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,FALSE,$11,$12,1,$12)`,
      [id, centerId, center.owner_uid || '', uid, JSON.stringify(members),
        String(b.studentId || '').slice(0, 64), String(b.studentName || '').slice(0, 120),
        String(b.type || 'INFO').slice(0, 32), String(b.title || '').trim().slice(0, 160),
        String(b.message || '').trim().slice(0, 800), b.sentTelegram === true, nowEpoch()]
    );
    // Ota-ona qurilmasiga push: ilova yopiq bo'lsa ham bildirishnoma kelishi uchun
    const pushTitle = String(b.title || '').trim().slice(0, 160) || 'Yangi xabar';
    const pushBody = String(b.message || '').trim().slice(0, 240) || String(b.type || '');
    const pushStudent = String(b.studentId || '').trim();
    if (pushStudent) {
      pushToStudentParents(centerId, [pushStudent], pushTitle, pushBody, String(b.type || 'INFO').toLowerCase());
    } else {
      sendPushToCenter(centerId, { title: pushTitle, body: pushBody, kind: 'PARENT' })
        .catch((e) => console.error('[push] markaz ota-onalari:', e.message));
    }
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/notifications/read', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const notificationId = String(b.notificationId || '').trim();
  if (!notificationId) return res.status(400).json({ error: "Bildirishnoma ID kerak." });
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    await pool.query(
      `UPDATE notification_records SET read = TRUE, version = version + 1, updated_at_epoch = $1
       WHERE id = $2 AND center_id = $3 AND ($4::text = '' OR student_id IN (
         SELECT id FROM students WHERE center_id = $3 AND teacher_uid = $4))`,
      [nowEpoch(), notificationId, centerId, teacherUid || '']
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: uy vazifasi va ommaviy davomat ---
const HOMEWORK_STATUSES = new Set(['BAJARILDI', 'QISMAN', 'BAJARILMADI']);

function memberListFor(center, uid) {
  return [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, uid].filter(Boolean))].slice(0, 50);
}

async function studentsInCenter(centerId, ids) {
  const clean = [...new Set(ids.map((x) => String(x || '').trim()).filter(Boolean))].slice(0, 500);
  if (!clean.length) return new Map();
  const rows = (await pool.query(
    'SELECT id, group_id FROM students WHERE center_id = $1 AND id = ANY($2::text[])',
    [centerId, clean]
  )).rows;
  return new Map(rows.map((r) => [r.id, r.group_id]));
}

// Ball jadvali: admin kaliti yoki shu markaz o'qituvchisining tokeni
async function ownStudentIds(centerId, ids, teacherUid) {
  const list = (ids || []).map((x) => String(x || '')).filter(Boolean);
  if (!list.length || !teacherUid) return new Set();
  const rows = (await pool.query(
    'SELECT id FROM students WHERE center_id = $1 AND id = ANY($2::text[]) AND teacher_uid = $3',
    [centerId, list, teacherUid]
  )).rows;
  return new Set(rows.map((r) => r.id));
}

async function requireGradeAccess(req, centerId) {
  const center = await requireAdminCenter(req, centerId);
  if (center) return { center, teacherUid: null };
  const token = (req.headers.authorization || '').replace(/^Bearer /, '').trim();
  const payload = verifyToken(token);
  if (payload && payload.role === 'TEACHER' && payload.centerId === centerId) {
    const c = (await pool.query('SELECT * FROM centers WHERE id = $1 LIMIT 1', [centerId])).rows[0];
    if (c && String(c.status || 'ACTIVE').toUpperCase() !== 'SUSPENDED') {
      // Admin bloklagan ustoz tokeni 12 soat davomida ishlamasligi kerak
      if (payload.teacherUid) {
        const t = (await pool.query('SELECT active FROM teachers WHERE center_id = $1 AND teacher_uid = $2 LIMIT 1', [centerId, payload.teacherUid])).rows[0];
        if (t && t.active === false) return null;
      }
      return { center: c, teacherUid: payload.teacherUid || '' };
    }
  }
  return null;
}

// Yozuv id si boshqa markazga tegishli bo'lsa true (ON CONFLICT orqali boshqa markaz ma'lumotini o'zgartirmaslik uchun)
async function idBelongsToOtherCenter(table, id, centerId) {
  if (!id) return false;
  const allowed = { students: 1, teachers: 1, study_groups: 1, assessment_tests: 1, homework_records: 1 };
  if (!allowed[table]) throw new Error("Noma'lum jadval");
  const r = (await pool.query(`SELECT center_id FROM ${table} WHERE id = $1 LIMIT 1`, [id])).rows[0];
  return !!r && r.center_id !== centerId;
}

// --- BALL JADVALI: katakchalar (admin) va baholar (admin yoki o'qituvchi) ---
app.get('/api/center/grade-table', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const centerId = String(req.query.centerId || '').trim();
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const columns = (await pool.query(
      'SELECT id, name, sort_order FROM grade_columns WHERE center_id = $1 ORDER BY sort_order ASC, created_at_epoch ASC',
      [centerId]
    )).rows;
    // Ustoz faqat o'z o'quvchilarining baholarini ko'radi (admin hammasini)
    const scores = access.teacherUid === null
      ? (await pool.query(
          'SELECT column_id, student_id, score FROM grade_scores WHERE center_id = $1',
          [centerId]
        )).rows
      : (await pool.query(
          `SELECT column_id, student_id, score FROM grade_scores
           WHERE center_id = $1
             AND student_id IN (SELECT id FROM students WHERE center_id = $1 AND teacher_uid = $2)`,
          [centerId, access.teacherUid]
        )).rows;
    res.json({ columns, scores });
  } catch (err) {
    console.error('[grade-table]', err.message);
    res.status(500).json({ error: 'Serverda xatolik yuz berdi.' });
  }
});

app.post('/api/center/grade-columns/save', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const name = String(b.name || '').trim().slice(0, 60);
  if (!name) return res.status(400).json({ error: "Katakcha nomi bo'sh bo'lmasin." });
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const id = String(b.id || '').trim() || `gc_${crypto.randomBytes(8).toString('hex')}`;
    const order = (await pool.query(
      'SELECT COALESCE(MAX(sort_order), -1) + 1 AS n FROM grade_columns WHERE center_id = $1', [centerId]
    )).rows[0].n;
    await pool.query(
      `INSERT INTO grade_columns (id, center_id, name, sort_order, created_at_epoch)
       VALUES ($1, $2, $3, $4, $5)
       ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name
       WHERE grade_columns.center_id = EXCLUDED.center_id`,
      [id, centerId, name, Number(order), nowEpoch()]
    );
    res.json({ ok: true, id });
  } catch (err) {
    console.error('[grade]', err.message);
    res.status(500).json({ error: 'Serverda xatolik yuz berdi.' });
  }
});

app.post('/api/center/grade-columns/delete', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const id = String(b.id || '').trim();
  if (!id) return res.status(400).json({ error: "Katakcha ID kerak." });
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    await pool.query('DELETE FROM grade_scores WHERE column_id = $1 AND center_id = $2', [id, centerId]);
    await pool.query('DELETE FROM grade_columns WHERE id = $1 AND center_id = $2', [id, centerId]);
    res.json({ ok: true });
  } catch (err) {
    console.error('[grade]', err.message);
    res.status(500).json({ error: 'Serverda xatolik yuz berdi.' });
  }
});

// score null bo'lsa baho o'chiriladi (katakcha "qo'yilmagan" holatga qaytadi)
app.post('/api/center/grade-scores/save', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const columnId = String(b.columnId || '').trim();
  const studentId = String(b.studentId || '').trim();
  const raw = b.score;
  const clear = raw === null || raw === undefined || raw === '';
  const score = clear ? null : Number(raw);
  if (!columnId || !studentId) return res.status(400).json({ error: "Katakcha yoki o'quvchi ko'rsatilmagan." });
  if (!clear && (!Number.isFinite(score) || score < 0 || score > 100)) {
    return res.status(400).json({ error: "Baho 0 dan 100 gacha bo'lishi kerak." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const col = (await pool.query(
      'SELECT id FROM grade_columns WHERE id = $1 AND center_id = $2', [columnId, centerId]
    )).rows[0];
    if (!col) return res.status(404).json({ error: 'Katakcha topilmadi.' });
    const groups = await studentsInCenter(centerId, [studentId]);
    if (!groups.has(studentId)) return res.status(404).json({ error: 'Talaba topilmadi.' });
    if (access.teacherUid !== null) {
      const st = (await pool.query('SELECT teacher_uid FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [studentId, centerId])).rows[0];
      if (!st || st.teacher_uid !== access.teacherUid) {
        return res.status(403).json({ error: "Faqat o'zingizning o'quvchilaringizga baho qo'ya olasiz." });
      }
    }
    if (clear) {
      await pool.query('DELETE FROM grade_scores WHERE column_id = $1 AND student_id = $2', [columnId, studentId]);
    } else {
      await pool.query(
        `INSERT INTO grade_scores (column_id, student_id, center_id, score, updated_at_epoch)
         VALUES ($1, $2, $3, $4, $5)
         ON CONFLICT (column_id, student_id) DO UPDATE SET score = EXCLUDED.score, updated_at_epoch = EXCLUDED.updated_at_epoch`,
        [columnId, studentId, centerId, score, nowEpoch()]
      );
    }
    res.json({ ok: true });
  } catch (err) {
    console.error('[grade]', err.message);
    res.status(500).json({ error: 'Serverda xatolik yuz berdi.' });
  }
});

app.post('/api/center/homework/save', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const studentId = String(b.studentId || '').trim();
  const assignedDate = String(b.assignedDate || '').trim();
  const status = String(b.status || '').trim().toUpperCase();
  if (!studentId || !/^\d{4}-\d{2}-\d{2}$/.test(assignedDate) || !HOMEWORK_STATUSES.has(status)) {
    return res.status(400).json({ error: "Uy vazifasi ma'lumoti noto'g'ri." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    if (await idBelongsToOtherCenter('homework_records', String(b.id || '').trim(), centerId)) return res.status(403).json({ error: "Bu yozuv boshqa markazga tegishli." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    const groups = await studentsInCenter(centerId, [studentId]);
    if (!groups.has(studentId)) return res.status(404).json({ error: 'Talaba topilmadi.' });
    if (teacherUid && !(await ownStudentIds(centerId, [studentId], teacherUid)).has(studentId)) return res.status(403).json({ error: 'Bu o\'quvchi sizning guruhingizda emas.' });
    const id = String(b.id || '').trim() || `hw_${studentId}_${assignedDate.replace(/-/g, '')}`;
    const uid = center.owner_uid || `admin_${centerId}`;
    await pool.query(
      `INSERT INTO homework_records (
        id, center_id, owner_uid, teacher_uid, member_uids, student_id, group_id,
        assigned_date, title, content, completion_status, readiness_score, teacher_comment,
        version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11,$12,$13,1,$14,$14)
      ON CONFLICT (id) DO UPDATE SET
        title = EXCLUDED.title, content = EXCLUDED.content,
        completion_status = EXCLUDED.completion_status, readiness_score = EXCLUDED.readiness_score,
        teacher_comment = EXCLUDED.teacher_comment,
        version = homework_records.version + 1, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [id, centerId, center.owner_uid || '', uid, JSON.stringify(memberListFor(center, uid)), studentId,
        groups.get(studentId) || '', assignedDate, String(b.title || '').trim().slice(0, 150),
        String(b.content || '').trim().slice(0, 1000), status,
        Math.min(100, Math.max(0, Number(b.readinessScore || 0))), String(b.comment || '').trim().slice(0, 500),
        nowEpoch()]
    );
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/homework/bulk', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const assignedDate = String(b.assignedDate || '').trim();
  const status = String(b.status || '').trim().toUpperCase();
  const ids = Array.isArray(b.studentIds) ? b.studentIds : [];
  if (!ids.length || !/^\d{4}-\d{2}-\d{2}$/.test(assignedDate) || !HOMEWORK_STATUSES.has(status)) {
    return res.status(400).json({ error: "Uy vazifasi ma'lumoti noto'g'ri." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    const groups = await studentsInCenter(centerId, ids);
    if (teacherUid) { const own = await ownStudentIds(centerId, [...groups.keys()], teacherUid); for (const id of [...groups.keys()]) if (!own.has(id)) groups.delete(id); }
    const uid = center.owner_uid || `admin_${centerId}`;
    const members = JSON.stringify(memberListFor(center, uid));
    const safeDate = assignedDate.replace(/-/g, '');
    const now = nowEpoch();
    let saved = 0;
    for (const [studentId, groupId] of groups) {
      await pool.query(
        `INSERT INTO homework_records (
          id, center_id, owner_uid, teacher_uid, member_uids, student_id, group_id,
          assigned_date, title, content, completion_status, readiness_score, teacher_comment,
          version, created_at_epoch, updated_at_epoch
        ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,'',$10,$11,$12,1,$13,$13)
        ON CONFLICT (id) DO UPDATE SET
          title = EXCLUDED.title, completion_status = EXCLUDED.completion_status,
          readiness_score = EXCLUDED.readiness_score, teacher_comment = EXCLUDED.teacher_comment,
          version = homework_records.version + 1, updated_at_epoch = EXCLUDED.updated_at_epoch`,
        [`hw_${studentId}_${safeDate}`, centerId, center.owner_uid || '', uid, members, studentId, groupId || '',
          assignedDate, String(b.title || '').trim().slice(0, 150), status,
          Math.min(100, Math.max(0, Number(b.readinessScore || 0))), String(b.comment || '').trim().slice(0, 500), now]
      );
      saved += 1;
    }
    res.json({ ok: true, saved });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/attendance/bulk', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const date = String(b.date || '').trim();
  const status = String(b.status || '').trim().toUpperCase();
  const items = Array.isArray(b.students) ? b.students : [];
  if (!items.length || !/^\d{4}-\d{2}-\d{2}$/.test(date) || !ATTENDANCE_STATUSES.has(status)) {
    return res.status(400).json({ error: "Davomat ma'lumoti noto'g'ri." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    const groups = await studentsInCenter(centerId, items.map((i) => i && i.id));
    if (teacherUid) { const own = await ownStudentIds(centerId, [...groups.keys()], teacherUid); for (const id of [...groups.keys()]) if (!own.has(id)) groups.delete(id); }
    const uid = center.owner_uid || `admin_${centerId}`;
    const members = JSON.stringify(memberListFor(center, uid));
    const monthKey = date.slice(0, 7);
    const note = String(b.note || '').trim().slice(0, 300);
    const now = nowEpoch();
    let saved = 0;
    for (const item of items) {
      const studentId = String(item?.id || '').trim();
      if (!groups.has(studentId)) continue;
      const docId = String(item.docId || '').trim() || `${studentId}_${date.replace(/-/g, '')}`;
      const version = Math.max(1, Number(item.version || 0) + 1);
      await pool.query(
        `INSERT INTO attendance_records (
          id, center_id, owner_uid, teacher_uid, member_uids, student_id, group_id,
          date, month_key, status, note, version, created_at_epoch, updated_at_epoch
        ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11,$12,$13,$13)
        ON CONFLICT (id) DO UPDATE SET
          status = EXCLUDED.status, note = EXCLUDED.note,
          version = EXCLUDED.version, updated_at_epoch = EXCLUDED.updated_at_epoch`,
        [docId, centerId, center.owner_uid || '', uid, members, studentId, groups.get(studentId) || '',
          date, monthKey, status, note, version, now]
      );
      saved += 1;
    }
    res.json({ ok: true, saved });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: testlar va natijalar ---
app.post('/api/center/tests/save-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const id = String(b.id || '').trim();
  const title = String(b.title || '').trim().slice(0, 160);
  const questions = Array.isArray(b.questions) ? b.questions.slice(0, 300) : [];
  if (!id || !title || !questions.length) {
    return res.status(400).json({ error: "Test ma'lumoti to'liq emas." });
  }
  const mode = String(b.availabilityMode || 'DOIMIY').toUpperCase() === 'CHEGARALANGAN' ? 'CHEGARALANGAN' : 'DOIMIY';
  const start = Math.max(0, Number(b.windowStartEpoch || 0));
  const end = Math.max(0, Number(b.windowEndEpoch || 0));
  if (mode === 'CHEGARALANGAN' && (start <= 0 || end <= start)) {
    return res.status(400).json({ error: "Chegaralangan test uchun vaqtni to'g'ri belgilang." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    if (await idBelongsToOtherCenter('assessment_tests', String(b.id || '').trim(), centerId)) return res.status(403).json({ error: "Bu yozuv boshqa markazga tegishli." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    if (teacherUid) {
      const row = (await pool.query('SELECT teacher_uid FROM assessment_tests WHERE id = $1 AND center_id = $2 LIMIT 1', [id, centerId])).rows[0];
      if (row && row.teacher_uid !== teacherUid) return res.status(403).json({ error: "Bu yozuv sizga tegishli emas." });
    }
    const uid = teacherUid || center.owner_uid || `admin_${centerId}`;
    const members = JSON.stringify(memberListFor(center, uid));
    const now = nowEpoch();
    const anchorCalibrated = questions.some((q) => String(q?.anchorId || '').trim() !== '');
    await pool.query(
      `INSERT INTO assessment_tests (
        id, center_id, owner_uid, teacher_uid, member_uids, title, subject, group_id,
        duration_minutes, question_count, questions_json, anchor_calibrated,
        availability_mode, window_start_epoch, window_end_epoch,
        version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11::jsonb,$12,$13,$14,$15,1,$16,$16)
      ON CONFLICT (id) DO UPDATE SET
        title = EXCLUDED.title, subject = EXCLUDED.subject, group_id = EXCLUDED.group_id,
        duration_minutes = EXCLUDED.duration_minutes, question_count = EXCLUDED.question_count,
        questions_json = EXCLUDED.questions_json, anchor_calibrated = EXCLUDED.anchor_calibrated,
        availability_mode = EXCLUDED.availability_mode, window_start_epoch = EXCLUDED.window_start_epoch,
        window_end_epoch = EXCLUDED.window_end_epoch, version = assessment_tests.version + 1,
        updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [id, centerId, center.owner_uid || '', uid, members, title,
        String(b.subject || '').trim().slice(0, 100), String(b.groupId || '').slice(0, 64),
        Math.min(360, Math.max(1, Number(b.durationMinutes || 30))), questions.length,
        JSON.stringify(questions), anchorCalibrated, mode, mode === 'CHEGARALANGAN' ? start : 0,
        mode === 'CHEGARALANGAN' ? end : 0, now]
    );
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/tests/delete-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const testId = String(b.testId || '').trim();
  if (!testId) return res.status(400).json({ error: "Test ID kerak." });
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    if (teacherUid) {
      const own = (await pool.query('SELECT id FROM assessment_tests WHERE id = $1 AND center_id = $2 AND teacher_uid = $3 LIMIT 1', [testId, centerId, teacherUid])).rows[0];
      if (!own) return res.status(403).json({ error: "Bu testni o'chirish huquqi yo'q." });
    }
    await pool.query('DELETE FROM test_attempts WHERE test_id = $1 AND center_id = $2', [testId, centerId]);
    await pool.query('DELETE FROM assessment_tests WHERE id = $1 AND center_id = $2', [testId, centerId]);
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- JURNAL: qo'lda test balini kiritish (qog'oz test va h.k.) ---
// Ustoz yoki admin o'quvchining test foizini sana bo'yicha saqlaydi. Yozuv test_attempts ga
// mode='QOLDA' bilan tushadi, shuning uchun reyting va o'rtacha avtomatik hisobga oladi.
app.post('/api/center/journal/test-score', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const studentId = String(b.studentId || '').trim();
  const date = String(b.date || '').trim();
  const title = String(b.title || '').trim().slice(0, 160) || "Qo'lda test";
  const percentage = Number(b.percentage);
  if (!studentId || !/^\d{4}-\d{2}-\d{2}$/.test(date) || !Number.isFinite(percentage) || percentage < 0 || percentage > 100) {
    return res.status(400).json({ error: "Test balini 0 dan 100 gacha va sanani to'g'ri kiriting." });
  }
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    const student = (await pool.query('SELECT group_id FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [studentId, centerId])).rows[0];
    if (!student) return res.status(404).json({ error: 'Talaba topilmadi.' });
    if (teacherUid && !(await ownStudentIds(centerId, [studentId], teacherUid)).has(studentId)) {
      return res.status(403).json({ error: "Bu o'quvchi sizning guruhingizda emas." });
    }
    const uid = center.owner_uid || `admin_${centerId}`;
    const members = JSON.stringify(memberListFor(center, uid));
    const now = nowEpoch();
    const submitted = Math.floor(new Date(`${date}T12:00:00Z`).getTime() / 1000);
    // ID sana va test nomidan tuziladi: bir kunda turli testlar bir-birini ustiga yozmasin
    const titleKey = require('crypto').createHash('sha1').update(title, 'utf8').digest('hex').slice(0, 24);
    const id = `mt_${studentId}_${date.replace(/-/g, '')}_${titleKey}`.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 200);
    const pct = Math.round(percentage * 10) / 10;
    await pool.query(
      `INSERT INTO test_attempts (
        id, center_id, owner_uid, teacher_uid, member_uids, attempt_key, test_id, test_title,
        student_id, group_id, mode, answers_json, correct_count, wrong_count, percentage,
        wrong_questions_json, uncertain_questions_json, rasch_theta, rasch_se,
        submitted_at_epoch, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$1,$6,$7,$8,$9,'QOLDA','[]'::jsonb,0,0,$10,'[]'::jsonb,'[]'::jsonb,0,0,$11,1,$12,$12)
      ON CONFLICT (id) DO UPDATE SET
        test_title = EXCLUDED.test_title, percentage = EXCLUDED.percentage,
        submitted_at_epoch = EXCLUDED.submitted_at_epoch, version = test_attempts.version + 1,
        updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [id, centerId, center.owner_uid || '', uid, members, `manual_${date}`, title,
        studentId, student.group_id || '', pct, submitted, now]
    );
    // Ota-onaga darhol: test natijasi
    pushToStudentParents(centerId, [studentId], 'Test natijasi', `${title}: ${Number(pct).toFixed(1)}%`, 'score');
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/attempts/save-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const attemptKey = String(b.attemptKey || '').replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 64);
  const testId = String(b.testId || '').trim();
  const studentId = String(b.studentId || '').trim();
  if (!attemptKey || !testId || !studentId) return res.status(400).json({ error: "Natija ma'lumoti to'liq emas." });
  try {
    await ensureSchema();
    const access = await requireGradeAccess(req, centerId);
    if (!access) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const center = access.center;
    const teacherUid = access.teacherUid;
    const test = (await pool.query('SELECT title, group_id FROM assessment_tests WHERE id = $1 AND center_id = $2 LIMIT 1', [testId, centerId])).rows[0];
    if (!test) return res.status(404).json({ error: 'Test topilmadi.' });
    const student = (await pool.query('SELECT group_id FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [studentId, centerId])).rows[0];
    if (!student) return res.status(404).json({ error: 'Talaba topilmadi.' });
    if (teacherUid && !(await ownStudentIds(centerId, [studentId], teacherUid)).has(studentId)) return res.status(403).json({ error: "Bu o'quvchi sizning guruhingizda emas." });
    const uid = center.owner_uid || `admin_${centerId}`;
    const members = JSON.stringify(memberListFor(center, uid));
    const now = nowEpoch();
    const correct = Math.max(0, Number(b.correctCount || 0));
    const wrong = Math.max(0, Number(b.wrongCount || 0));
    const result = await pool.query(
      `INSERT INTO test_attempts (
        id, center_id, owner_uid, teacher_uid, member_uids, attempt_key, test_id, test_title,
        student_id, group_id, mode, answers_json, correct_count, wrong_count, percentage,
        wrong_questions_json, uncertain_questions_json, rasch_theta, rasch_se,
        submitted_at_epoch, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$1,$6,$7,$8,$9,$10,$11::jsonb,$12,$13,$14,$15::jsonb,$16::jsonb,$17,$18,$19,1,$19,$19)
      ON CONFLICT (id) DO NOTHING`,
      [attemptKey, centerId, center.owner_uid || '', uid, members, testId, String(test.title || '').slice(0, 160),
        studentId, student.group_id || '', String(b.mode || 'ONLAYN').slice(0, 32),
        JSON.stringify(Array.isArray(b.answers) ? b.answers.map(String).slice(0, 300) : []),
        correct, wrong, Math.min(100, Math.max(0, Number(b.percentage || 0))),
        JSON.stringify(Array.isArray(b.wrongQuestions) ? b.wrongQuestions.map(Number) : []),
        JSON.stringify(Array.isArray(b.uncertainQuestions) ? b.uncertainQuestions.map(Number) : []),
        Number(b.raschTheta || 0), Number(b.raschSe || 0), now]
    );
    res.json({ ok: true, inserted: result.rowCount === 1 });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: ustozlar ---
function cleanIdList(list, max = 50) {
  return (Array.isArray(list) ? list : []).map((x) => String(x || '').trim()).filter(Boolean).slice(0, max);
}

app.post('/api/center/teachers/save-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const id = String(b.id || '').trim();
  const fullName = String(b.fullName || '').trim().slice(0, 120);
  const login = normalizeLogin(b.portalLogin).slice(0, 64);
  const code = normalizeCode(b.portalCode).slice(0, 32);
  if (!id || !fullName || !login || !code) return res.status(400).json({ error: "Ustoz ma'lumoti to'liq emas." });
  const groupIds = cleanIdList(b.assignedGroupIds);
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    if (await idBelongsToOtherCenter('teachers', String(b.id || '').trim(), centerId)) return res.status(403).json({ error: "Bu yozuv boshqa markazga tegishli." });
    const teacherUid = String(b.teacherUid || '').trim() || `claimed_${id}`;
    const members = JSON.stringify(memberListFor(center, teacherUid));
    const inviteKey = computePortalKey(login, code);
    const now = nowEpoch();
    const active = b.active !== false;
    const version = Math.max(1, Number(b.version || 1));
    await pool.query(
      `INSERT INTO teachers (
        id, center_id, owner_uid, teacher_uid, member_uids, full_name, email, phone, subject,
        active, portal_login, portal_code, invite_key, last_invite_key, assigned_group_ids,
        can_manage_students, can_manage_tests, can_manage_payments, salary_percent,
        version, created_at_epoch, updated_at_epoch
      ) VALUES ($1,$2,$3,$4,$5::jsonb,$6,$7,$8,$9,$10,$11,$12,$13,'',$14::jsonb,$15,$16,$17,$18,$19,$20,$20)
      ON CONFLICT (id) DO UPDATE SET
        member_uids = EXCLUDED.member_uids, full_name = EXCLUDED.full_name, phone = EXCLUDED.phone,
        subject = EXCLUDED.subject, portal_login = EXCLUDED.portal_login, portal_code = EXCLUDED.portal_code,
        invite_key = EXCLUDED.invite_key, assigned_group_ids = EXCLUDED.assigned_group_ids,
        can_manage_students = EXCLUDED.can_manage_students, can_manage_tests = EXCLUDED.can_manage_tests,
        can_manage_payments = EXCLUDED.can_manage_payments, salary_percent = EXCLUDED.salary_percent,
        version = EXCLUDED.version, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [id, centerId, center.owner_uid || '', teacherUid, members, fullName,
        String(b.email || '').trim().slice(0, 200), String(b.phone || '').trim().slice(0, 40),
        String(b.subject || 'Umumiy').trim().slice(0, 100), active, login, code, inviteKey,
        JSON.stringify(groupIds), b.canManageStudents !== false, b.canManageTests !== false,
        b.canManagePayments === true, Math.min(100, Math.max(0, Number(b.salaryPercent ?? 40))), version, now]
    );
    // Guruhlarga biriktirish: tanlanganlar yangilanadi, olib tashlanganlardan ustoz chiqariladi
    await pool.query(
      `UPDATE study_groups SET assigned_teacher_id = $1, teacher_name = $2, teacher_uid = $3,
         version = version + 1, updated_at_epoch = $4
       WHERE center_id = $5 AND id = ANY($6::text[])
         AND (assigned_teacher_id <> $1 OR teacher_name <> $2 OR teacher_uid <> $3)`,
      [id, fullName, teacherUid, now, centerId, groupIds]
    );
    await pool.query(
      `UPDATE students SET teacher_uid = $1, version = version + 1, updated_at_epoch = $2
       WHERE center_id = $3 AND group_id = ANY($4::text[]) AND teacher_uid <> $1 AND manual_teacher = false`,
      [teacherUid, now, centerId, groupIds]
    );
    await pool.query(
      `UPDATE study_groups SET assigned_teacher_id = '', version = version + 1, updated_at_epoch = $1
       WHERE center_id = $2 AND assigned_teacher_id = $3 AND NOT (id = ANY($4::text[]))`,
      [now, centerId, id, groupIds]
    );
    res.json({ ok: true, id, teacherUid });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/teachers/toggle-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const teacherId = String(b.teacherId || '').trim();
  if (!teacherId) return res.status(400).json({ error: "Ustoz ID kerak." });
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    await pool.query(
      'UPDATE teachers SET active = $1, version = version + 1, updated_at_epoch = $2 WHERE id = $3 AND center_id = $4',
      [b.active === true, nowEpoch(), teacherId, centerId]
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/teachers/delete-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const teacherId = String(b.teacherId || '').trim();
  if (!teacherId) return res.status(400).json({ error: "Ustoz ID kerak." });
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    await pool.query('DELETE FROM teachers WHERE id = $1 AND center_id = $2', [teacherId, centerId]);
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/teachers/sync-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const teacherId = String(b.teacherId || '').trim();
  const teacherUid = String(b.teacherUid || '').trim();
  const groupIds = cleanIdList(b.groupIds, 200);
  if (!teacherId || !teacherUid) return res.status(400).json({ error: "Ustoz ma'lumoti to'liq emas." });
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const now = nowEpoch();
    await pool.query(
      `UPDATE study_groups SET teacher_uid = $1, updated_at_epoch = $2
       WHERE center_id = $3 AND (assigned_teacher_id = $4 OR id = ANY($5::text[])) AND teacher_uid <> $1`,
      [teacherUid, now, centerId, teacherId, groupIds]
    );
    await pool.query(
      `UPDATE students SET teacher_uid = $1, updated_at_epoch = $2
       WHERE center_id = $3 AND group_id = ANY($4::text[]) AND teacher_uid <> $1`,
      [teacherUid, now, centerId, groupIds]
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: markaz sozlamalari ---
app.post('/api/center/settings/weights', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  // Davomat ballga kirmaydi: faqat test va uy vazifasi foizi yig'indisi 100 bo'lishi kerak
  const t = Math.round(Number(b.testWeight)), a = 0, h = Math.round(Number(b.homeworkWeight));
  if (t + h !== 100 || [t, h].some((x) => x < 0 || x > 100)) {
    return res.status(400).json({ error: "Baholash foizlari yig'indisi 100% bo'lishi shart." });
  }
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    await pool.query(
      `UPDATE centers SET name = $1, test_weight = $2, attendance_weight = $3, homework_weight = $4,
         parent_portal_enabled = $5, version = version + 1, updated_at_epoch = $6
       WHERE id = $7`,
      [String(b.name || '').trim().slice(0, 120), t, a, h, b.parentPortalEnabled !== false, nowEpoch(), centerId]
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/settings/update-config', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const url = String(b.downloadUrl || '').trim().slice(0, 300);
  if (url && !/^https:\/\/[^\s]+$/i.test(url)) {
    return res.status(400).json({ error: "Yuklab olish havolasi https:// bilan boshlanishi shart." });
  }
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    await pool.query(
      `UPDATE centers SET latest_app_version_code = $1, latest_app_version_name = $2,
         update_download_url = $3, update_notes = $4, github_update_repo = $5,
         version = version + 1, updated_at_epoch = $6
       WHERE id = $7`,
      [Math.min(1000000, Math.max(0, Number(b.latestVersionCode || 0))),
        String(b.latestVersionName || '').trim().slice(0, 32), url,
        String(b.updateNotes || '').trim().slice(0, 500), String(b.githubRepo || '').trim().slice(0, 120),
        nowEpoch(), centerId]
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/settings/admin-code', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const code = normalizeAdminCode(b.code || '');
  if (code.length < 6) return res.status(400).json({ error: "Yangi Admin kodi kamida 6 ta belgidan iborat bo'lishi kerak." });
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const newKey = computeAdminKey(code);
    const oldKey = String(req.get('x-access-key') || '').trim();
    const now = nowEpoch();
    const clash = (await pool.query(
      'SELECT center_id FROM admin_portals WHERE admin_key = $1 AND center_id <> $2 LIMIT 1', [newKey, centerId]
    )).rows[0];
    if (clash) return res.status(409).json({ error: "Bu Admin kodi boshqa markazda ishlatilgan." });
    await pool.query(
      `INSERT INTO admin_portals (admin_key, center_id, center_name, owner_uid, active, version, created_at_epoch, updated_at_epoch)
       VALUES ($1, $2, $3, $4, TRUE, 1, $5, $5)
       ON CONFLICT (admin_key) DO UPDATE SET center_id = EXCLUDED.center_id, center_name = EXCLUDED.center_name,
         active = TRUE, version = admin_portals.version + 1, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [newKey, centerId, String(center.name || '').slice(0, 120), center.owner_uid || '', now]
    );
    await pool.query(
      `UPDATE centers SET admin_code_hash = $1, last_admin_key = $1, version = version + 1, updated_at_epoch = $2
       WHERE id = $3`,
      [newKey, now, centerId]
    );
    if (oldKey && oldKey !== newKey && /^[a-f0-9]{64}$/.test(oldKey)) {
      await pool.query('DELETE FROM admin_portals WHERE admin_key = $1 AND center_id = $2', [oldKey, centerId]).catch(() => {});
    }
    res.json({ ok: true, adminKey: newKey });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- ADMIN YOZISH: ota-ona kabineti snapshot ---
const PARENT_SNAPSHOT_COLUMNS = new Set([
  'center_id', 'center_name', 'student_id', 'student_name', 'group_name', 'subject', 'teacher_name',
  'enrolled_date', 'portal_login', 'parent_portal_enabled', 'overall_rating_score', 'average_test_percent',
  'attendance_percent', 'homework_completion_percent', 'average_readiness_score', 'rasch_theta',
  'has_rasch_theta', 'rasch_level_uz', 'present_count', 'absent_count', 'late_count', 'excused_count',
  'current_month_due', 'current_month_paid', 'current_month_debt', 'test_scores_history_json',
  'recent_tests_json', 'recent_attendance_json', 'recent_homework_json', 'recent_payments_json',
  'recent_alerts_json', 'group_rank', 'group_size', 'group_top_json', 'center_rank', 'center_size', 'center_top_json'
]);
const PARENT_SNAPSHOT_JSON_COLUMNS = new Set([
  'test_scores_history_json', 'recent_tests_json', 'recent_attendance_json', 'recent_homework_json',
  'recent_payments_json', 'recent_alerts_json', 'group_top_json', 'center_top_json'
]);

app.post('/api/center/parent-snapshot/save-admin', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const b = req.body || {};
  const centerId = String(b.centerId || '').trim();
  const portalKey = String(b.portalKey || '').trim();
  const row = b.row && typeof b.row === 'object' ? b.row : {};
  if (!/^[a-f0-9]{64}$/.test(portalKey)) return res.status(400).json({ error: "Kabinet kaliti noto'g'ri." });
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const owns = (await pool.query(
      'SELECT id FROM students WHERE center_id = $1 AND portal_key = $2 LIMIT 1', [centerId, portalKey]
    )).rows[0];
    if (!owns) return res.status(404).json({ error: "Bu kabinet markazga tegishli emas." });

    const cols = Object.keys(row).filter((c) => PARENT_SNAPSHOT_COLUMNS.has(c));
    const values = cols.map((c) => {
      const v = row[c];
      if (PARENT_SNAPSHOT_JSON_COLUMNS.has(c)) return typeof v === 'string' ? v : JSON.stringify(v ?? []);
      return v;
    });
    const now = nowEpoch();
    const allCols = ['portal_key', ...cols, 'version', 'created_at_epoch', 'updated_at_epoch'];
    const params = [portalKey, ...values, 1, now, now];
    const placeholders = params.map((_, i) => `$${i + 1}`).join(',');
    const updates = [...cols, 'updated_at_epoch'].map((c) => `${c} = EXCLUDED.${c}`).join(', ');
    await pool.query(
      `INSERT INTO parent_portals (${allCols.join(', ')}) VALUES (${placeholders})
       ON CONFLICT (portal_key) DO UPDATE SET ${updates}, version = parent_portals.version + 1`,
      params
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- OTA-ONA O'QISH (faqat o'z farzandi; kalit sarlavhada) ---
// --- SERVERDA REYTING (ilova hisoblash qoidasi bilan bir xil) ---
// Umumiy reyting = qo'yilgan bo'limlar bo'yicha og'irlikli o'rtacha:
// test (o'rtacha foiz), davomat (KELDI 1, KECHIKDI 0.75, SABABLI 0.85), vazifa (50% bajarilish + 50% tayyorlik),
// ball jadvali katakchalari (25%). Bo'lim baho qo'yilmagan bo'lsa og'irligi qolganlarga taqsimlanadi.
const HOMEWORK_CREDIT = { BAJARILDI: 1, QISMAN: 0.5, BAJARILMADI: 0 };

async function computeCenterRatings(centerId, day = null) {
  // day = { today, dayStart } bo'lsa faqat bugungi natijalar olinadi (ota-ona kabineti: har kuni 00:00 da 0)
  const testSql = day
    ? 'SELECT student_id, AVG(percentage) AS avg_pct FROM test_attempts WHERE center_id = $1 AND updated_at_epoch >= $2 GROUP BY student_id'
    : 'SELECT student_id, AVG(percentage) AS avg_pct FROM test_attempts WHERE center_id = $1 GROUP BY student_id';
  const hwSql = day
    ? 'SELECT student_id, completion_status, readiness_score FROM homework_records WHERE center_id = $1 AND assigned_date = $2 AND updated_at_epoch >= $3'
    : 'SELECT student_id, completion_status, readiness_score FROM homework_records WHERE center_id = $1';
  const gradeQuery = day
    ? Promise.resolve({ rows: [] })
    : pool.query('SELECT student_id, AVG(score) AS avg_score FROM grade_scores WHERE center_id = $1 GROUP BY student_id', [centerId]).catch(() => ({ rows: [] }));
  const [centerRes, studentsRes, testsRes, hwRes, gradesRes] = await Promise.all([
    pool.query('SELECT test_weight, attendance_weight, homework_weight FROM centers WHERE id = $1 LIMIT 1', [centerId]),
    pool.query('SELECT id, full_name, group_id FROM students WHERE center_id = $1', [centerId]),
    day ? pool.query(testSql, [centerId, day.dayStart]) : pool.query(testSql, [centerId]),
    day ? pool.query(hwSql, [centerId, day.today, day.dayStart]) : pool.query(hwSql, [centerId]),
    gradeQuery,
  ]);
  const center = centerRes.rows[0] || {};
  const wTest = Number(center.test_weight ?? 50) / 100;
  // Davomat ballga kirmaydi: reyting faqat test, uy vazifasi va baholardan hisoblanadi
  const wHw = Number(center.homework_weight ?? 25) / 100;
  const wGrade = 0.25;

  const testAvg = new Map(testsRes.rows.map((r) => [r.student_id, Number(r.avg_pct)]));
  const gradeAvg = new Map(gradesRes.rows.map((r) => [r.student_id, Number(r.avg_score)]));
  const hwByStudent = new Map();
  for (const r of hwRes.rows) {
    const e = hwByStudent.get(r.student_id) || { n: 0, pts: 0, ready: 0 };
    e.n += 1;
    e.pts += HOMEWORK_CREDIT[r.completion_status] ?? 1;
    e.ready += Number(r.readiness_score);
    hwByStudent.set(r.student_id, e);
  }

  return studentsRes.rows.map((st) => {
    const parts = [];
    if (testAvg.has(st.id)) parts.push([testAvg.get(st.id), wTest]);
    const hw = hwByStudent.get(st.id);
    if (hw && hw.n > 0) parts.push([((hw.pts / hw.n) * 100 * 0.5) + ((hw.ready / hw.n) * 0.5), wHw]);
    if (gradeAvg.has(st.id)) parts.push([gradeAvg.get(st.id), wGrade]);
    const weightSum = parts.reduce((a, [, w]) => a + w, 0);
    const score = weightSum > 0 ? parts.reduce((a, [v, w]) => a + v * w, 0) / weightSum : 0;
    return { id: st.id, name: st.full_name || '', groupId: st.group_id || '', score };
  });
}

// Ota-ona uchun: farzandining guruh va markazdagi o'rni hozirgi ma'lumotdan
function rankingForStudent(ratings, studentId, groupId) {
  const rank = (list) => {
    const sorted = [...list].sort((a, b) => b.score - a.score);
    const idx = sorted.findIndex((x) => x.id === studentId);
    return {
      rank: idx < 0 ? 0 : idx + 1,
      size: sorted.length,
      top: sorted.slice(0, 3).map((x, i) => ({
        place: i + 1,
        score: Number(x.score.toFixed(1)),
        isMe: x.id === studentId,
        label: x.name,
      })),
    };
  };
  const group = rank(ratings.filter((r) => r.groupId === groupId));
  return { group };
}

function center0Weight(found, key, fallback) {
  const v = found && found.center ? found.center[key] : undefined;
  return v === undefined || v === null ? fallback : v;
}

async function studentByPortalKey(portalKey) {
  if (!/^[a-f0-9]{64}$/.test(portalKey)) return null;
  const st = (await pool.query('SELECT * FROM students WHERE portal_key = $1 LIMIT 1', [portalKey])).rows[0];
  if (!st) return null;
  const center = (await pool.query('SELECT * FROM centers WHERE id = $1 LIMIT 1', [st.center_id])).rows[0];
  if (!center || String(center.status || 'ACTIVE').toUpperCase() === 'SUSPENDED') return null;
  if (center.parent_portal_enabled === false) return null;
  return { student: st, center };
}

function publicCenter(c) {
  // Admin kodi xeshlari ota-onaga ko'rinmaydi
  const { admin_code_hash, last_admin_key, ...rest } = c;
  return rest;
}

app.get('/api/parent/snapshot-key', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const portalKey = String(req.get('x-portal-key') || '').trim();
  try {
    await ensureSchema();
    const found = await studentByPortalKey(portalKey);
    if (!found) return res.status(401).json({ error: "Login yoki kirish kodi noto'g'ri." });
    const snap = (await pool.query('SELECT * FROM parent_portals WHERE portal_key = $1 LIMIT 1', [portalKey])).rows[0] || null;
    if (snap) {
      const cid = found.student.center_id;
      const sid = found.student.id;
      // Ota-ona kabineti: hamma natija (to'lovlardan tashqari) har kuni Toshkent vaqti bilan 00:00 da 0 dan boshlanadi.
      // Tarix bazada saqlanadi; bu yerda faqat bugungi yozuvlar olinadi.
      const today = new Date(Date.now() + 5 * 3600 * 1000).toISOString().slice(0, 10);
      const dayStart0 = Math.floor(Date.parse(`${today}T00:00:00Z`) / 1000) - 5 * 3600;
      // Admin "bugungi natijalarni 0 qilish" bossa, shu vaqtdan boshlab hisoblanadi (ma'lumot o'chmaydi)
      const resetAt = Math.max(0, Number(found.center.results_reset_epoch || 0));
      const dayStart = Math.max(dayStart0, resetAt);
      const day = { today, dayStart };
      const ATT_LABEL = { KELDI: 'Keldi', KELMADI: 'Kelmadi', KECHIKDI: 'Kechikdi', SABABLI: 'Sababli kelmadi' };
      const HW_LABEL = { BAJARILDI: 'Bajarildi', QISMAN: 'Qisman bajarildi', BAJARILMADI: 'Bajarilmadi' };
      snap.today_date = today;

      // 1) Bugungi reyting va guruh o'rni
      try {
        const ratings = await computeCenterRatings(cid, day);
        const { group } = rankingForStudent(ratings, sid, found.student.group_id || '');
        const me = ratings.find((r) => r.id === sid);
        const score = me ? Number(me.score.toFixed(1)) : 0;
        snap.overall_rating_score = score;
        snap.today_rating = score;
        // Bugun hali faoliyat bo'lmagan o'quvchi o'rinlashtirilmaydi (0 ball bilan "1-o'rin" bo'lib qolmasin)
        const active = score > 0;
        snap.group_rank = active ? group.rank : 0;
        snap.group_size = active ? group.size : 0;
        snap.group_top_json = JSON.stringify(group.top);
      } catch (e) {
        console.warn('[rating] hisoblashda xato:', e.message);
      }

      // 2) Ustoz galichkasi: faqat super admin tasdiqlagan ustoz uchun
      try {
        const grp = (await pool.query(
          'SELECT teacher_uid FROM study_groups WHERE id = $1 AND center_id = $2 LIMIT 1',
          [found.student.group_id || '', cid]
        )).rows[0];
        let teacherVerified = false;
        if (grp && grp.teacher_uid) {
          const t = (await pool.query(
            'SELECT verified FROM teachers WHERE center_id = $1 AND teacher_uid = $2 LIMIT 1',
            [cid, grp.teacher_uid]
          )).rows[0];
          teacherVerified = !!(t && t.verified);
        }
        snap.teacher_verified = teacherVerified;
      } catch (e) {
        console.warn('[teacher] xato:', e.message);
      }

      // 3) Bugungi test natijalari
      try {
        const tests = (await pool.query(
          `SELECT percentage, test_title, correct_count, wrong_count, rasch_theta, mode
             FROM test_attempts WHERE center_id = $1 AND student_id = $2 AND updated_at_epoch >= $3
            ORDER BY submitted_at_epoch DESC`,
          [cid, sid, dayStart]
        )).rows;
        const avg = tests.length ? tests.reduce((a, r) => a + Number(r.percentage || 0), 0) / tests.length : 0;
        snap.average_test_percent = Number(avg.toFixed(1));
        snap.today_test_percent = Number(avg.toFixed(1));
        snap.recent_tests_json = JSON.stringify(tests.slice(0, 12).map((a) => ({
          title: a.test_title || 'Test',
          mode: a.mode === 'QOLDA' ? "Qo'lda" : 'Onlayn',
          correct: Number(a.correct_count || 0),
          total: Number(a.correct_count || 0) + Number(a.wrong_count || 0),
          pct: Number(a.percentage || 0),
          theta: Number(a.rasch_theta || 0),
          wrong: ''
        })));
      } catch (e) {
        console.warn('[tests] xato:', e.message);
      }

      // 4) Bugungi davomat
      try {
        const attRows = (await pool.query(
          'SELECT date, status, note FROM attendance_records WHERE center_id = $1 AND student_id = $2 AND date = $3 AND updated_at_epoch >= $4 ORDER BY date DESC',
          [cid, sid, today, dayStart]
        )).rows;
        const cnt = (k) => attRows.filter((r) => r.status === k).length;
        const weighted = cnt('KELDI') * 1 + cnt('KECHIKDI') * 0.75 + cnt('SABABLI') * 0.85;
        snap.attendance_percent = attRows.length ? Number(((weighted / attRows.length) * 100).toFixed(1)) : 0;
        snap.absent_count = cnt('KELMADI');
        snap.late_count = cnt('KECHIKDI');
        snap.excused_count = cnt('SABABLI');
        snap.today_attendance_label = attRows.length ? (ATT_LABEL[attRows[0].status] || attRows[0].status) : '';
        snap.recent_attendance_json = JSON.stringify(attRows.slice(0, 15).map((r) => ({
          date: r.date, status: ATT_LABEL[r.status] || r.status, statusKey: r.status, note: r.note || ''
        })));
      } catch (e) {
        console.warn('[attendance] xato:', e.message);
      }

      // 5) Bugungi uy vazifasi
      try {
        const hwRows = (await pool.query(
          `SELECT assigned_date, title, completion_status, readiness_score, teacher_comment
             FROM homework_records WHERE center_id = $1 AND student_id = $2 AND assigned_date = $3 AND updated_at_epoch >= $4
            ORDER BY assigned_date DESC`,
          [cid, sid, today, dayStart]
        )).rows;
        const pts = hwRows.reduce((a, r) => a + (r.completion_status === 'BAJARILDI' ? 1 : r.completion_status === 'QISMAN' ? 0.5 : 0), 0);
        const done = hwRows.length ? (pts / hwRows.length) * 100 : 0;
        const ready = hwRows.length ? hwRows.reduce((a, r) => a + Number(r.readiness_score || 0), 0) / hwRows.length : 0;
        snap.homework_completion_percent = Number(done.toFixed(1));
        snap.average_readiness_score = Number(ready.toFixed(1));
        snap.today_homework_score = Number((hwRows.length ? done * 0.5 + ready * 0.5 : 0).toFixed(1));
        snap.recent_homework_json = JSON.stringify(hwRows.slice(0, 12).map((r) => ({
          date: r.assigned_date,
          title: r.title || '',
          status: HW_LABEL[r.completion_status] || r.completion_status,
          statusKey: r.completion_status,
          score: Number(r.readiness_score || 0),
          comment: r.teacher_comment || ''
        })));
      } catch (e) {
        console.warn('[homework] xato:', e.message);
      }
      // To'lovlar (recent_payments_json, current_month_*) o'zgarmaydi: ular admin/ustoz tomonidan yoziladi.
    }
    res.json({ row: snap });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Ota-ona ko'radigan test: to'g'ri javob (correctOption) olib tashlanadi
// Test shu o'quvchiga ko'rinadimi: alohida tayinlangan ro'yxat ustun; bo'lmasa sinf (group_id); ikkalasi ham bo'sh bo'lsa hammaga.
function parseAssignedStudentIds(test) {
  const raw = test.assigned_student_ids_json;
  const ids = Array.isArray(raw) ? raw : (() => { try { return JSON.parse(raw || '[]'); } catch (e) { return []; } })();
  return Array.isArray(ids) ? ids.map(String) : [];
}
function studentCanTakeTest(test, student) {
  const ids = parseAssignedStudentIds(test);
  if (ids.length) return ids.includes(String(student.id));
  if (test.group_id) return String(test.group_id) === String(student.group_id || '');
  return true;
}

function stripCorrectAnswers(test) {
  const qs = sanitizeJsonList(test.questions_json).map((q) => {
    const { correctOption, ...rest } = q || {};
    return rest;
  });
  return { ...test, questions_json: qs };
}

// O'qituvchi/admin: mavjud testni boshqa sinfga (guruhga) biriktiradi. groupId bo'sh bo'lsa barcha guruhlar.
app.post('/api/center/tests/assign-group', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const centerId = req.chatUser.centerId;
    const testId = sanitizeShort(req.body?.testId, 64);
    const groupId = sanitizeShort(req.body?.groupId, 64);
    if (!testId) return res.status(400).json({ error: "Test ID kerak." });
    const t = (await pool.query(
      'SELECT id, teacher_uid FROM assessment_tests WHERE id = $1 AND center_id = $2 LIMIT 1',
      [testId, centerId]
    )).rows[0];
    if (!t) return res.status(404).json({ error: 'Test topilmadi.' });
    if (req.chatUser.kind === 'TEACHER' && t.teacher_uid !== req.chatUser.teacherUid) {
      return res.status(403).json({ error: "Faqat o'zingiz yaratgan testni biriktira olasiz." });
    }
    if (groupId) {
      const g = (await pool.query(
        'SELECT id FROM study_groups WHERE id = $1 AND center_id = $2 LIMIT 1',
        [groupId, centerId]
      )).rows[0];
      if (!g) return res.status(404).json({ error: 'Sinf topilmadi.' });
    }
    await pool.query(
      `UPDATE assessment_tests SET group_id = $1, version = version + 1, updated_at_epoch = $2
       WHERE id = $3 AND center_id = $4`,
      [groupId, nowEpoch(), testId, centerId]
    );
    res.json({ ok: true, groupId });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'qituvchi/admin: testni alohida o'quvchilarga tayinlaydi. studentIds bo'sh bo'lsa tayinlash olib tashlanadi (sinf/hammaga qaytadi).
app.post('/api/center/tests/assign-students', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const centerId = req.chatUser.centerId;
    const testId = sanitizeShort(req.body?.testId, 64);
    const studentIds = (Array.isArray(req.body?.studentIds) ? req.body.studentIds : [])
      .map((x) => sanitizeShort(x, 64)).filter(Boolean).slice(0, 500);
    if (!testId) return res.status(400).json({ error: "Test ID kerak." });
    const t = (await pool.query(
      'SELECT id, teacher_uid FROM assessment_tests WHERE id = $1 AND center_id = $2 LIMIT 1',
      [testId, centerId]
    )).rows[0];
    if (!t) return res.status(404).json({ error: 'Test topilmadi.' });
    if (req.chatUser.kind === 'TEACHER' && t.teacher_uid !== req.chatUser.teacherUid) {
      return res.status(403).json({ error: "Faqat o'zingiz yaratgan testni biriktira olasiz." });
    }
    if (studentIds.length) {
      const found = (await pool.query(
        'SELECT id FROM students WHERE center_id = $1 AND id = ANY($2::text[])',
        [centerId, studentIds]
      )).rows.map((r) => r.id);
      const missing = studentIds.filter((id) => !found.includes(id));
      if (missing.length) return res.status(404).json({ error: "Ba'zi o'quvchilar topilmadi." });
    }
    await pool.query(
      `UPDATE assessment_tests SET assigned_student_ids_json = $1::jsonb, version = version + 1, updated_at_epoch = $2
       WHERE id = $3 AND center_id = $4`,
      [JSON.stringify(studentIds), nowEpoch(), testId, centerId]
    );
    res.json({ ok: true, studentIds });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Ota-ona uchun auth: x-portal-key sarlavhasi yoki PARENT JWT
async function resolveParent(req, res, next) {
  const pk = String(req.get('x-portal-key') || '').trim();
  if (pk) {
    const found = await studentByPortalKey(pk).catch(() => null);
    if (!found) return res.status(401).json({ error: "Login yoki kirish kodi noto'g'ri." });
    req.auth = { portalKey: pk, centerId: found.student.center_id, studentId: found.student.id };
    return next();
  }
  return requireRole('PARENT')(req, res, next);
}

// ---------- Test PDF: o'qituvchi yuklaydi, o'quvchi testda ko'radi ----------
// O'qituvchi/admin: testga PDF biriktiradi (base64). Test shu markazga tegishli bo'lishi shart.
app.post(PDF_UPLOAD_PATH, chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const centerId = req.chatUser.centerId;
    const testId = sanitizeShort(req.body?.testId, 64);
    const fileName = sanitizeShort(req.body?.fileName, 160) || 'test.pdf';
    const data = String(req.body?.dataBase64 || '');
    if (!testId || !data) return res.status(400).json({ error: "PDF ma'lumoti to'liq emas." });
    const t = (await pool.query('SELECT id FROM assessment_tests WHERE id = $1 AND center_id = $2 LIMIT 1', [testId, centerId])).rows[0];
    if (!t) return res.status(404).json({ error: 'Test topilmadi.' });
    const sizeBytes = Math.floor((data.length * 3) / 4);
    if (sizeBytes > PDF_MAX_BYTES) {
      return res.status(413).json({ error: "PDF hajmi 10 MB dan oshmasligi kerak." });
    }
    await pool.query(
      `INSERT INTO test_pdfs (test_id, center_id, file_name, data_b64, size_bytes, uploaded_at_epoch)
       VALUES ($1, $2, $3, $4, $5, $6)
       ON CONFLICT (test_id) DO UPDATE SET file_name = EXCLUDED.file_name, data_b64 = EXCLUDED.data_b64,
         size_bytes = EXCLUDED.size_bytes, uploaded_at_epoch = EXCLUDED.uploaded_at_epoch`,
      [testId, centerId, fileName, data, sizeBytes, nowEpoch()]
    );
    res.json({ ok: true, sizeBytes });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'quvchi: testning PDF'ini oladi (x-portal-key bilan, faqat o'z markazidagi test).
// Yengil meta: PDF versiyasi (yuklangan vaqt). Ilova o'zida saqlagan nusxani qayta yuklamaydi.
app.get('/api/parent/test-pdf-meta', resolveParent, async (req, res) => {
  try {
    await ensureSchema();
    const { centerId } = req.auth;
    const testId = sanitizeShort(req.query?.testId, 64);
    const r = (await pool.query(
      'SELECT file_name, uploaded_at_epoch, size_bytes FROM test_pdfs WHERE test_id = $1 AND center_id = $2 LIMIT 1',
      [testId, centerId]
    )).rows[0];
    if (!r) return res.status(404).json({ error: "Bu testda PDF yuklanmagan." });
    res.json({ fileName: r.file_name, uploadedAt: Number(r.uploaded_at_epoch), sizeBytes: Number(r.size_bytes) });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'qituvchi/admin: test ishlayotganda savollar PDF'ini ko'radi (chat sarlavhalari bilan)
app.get('/api/chat/test-pdf', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const testId = sanitizeShort(req.query?.testId, 64);
    const r = (await pool.query(
      'SELECT file_name, data_b64 FROM test_pdfs WHERE test_id = $1 AND center_id = $2 LIMIT 1',
      [testId, req.chatUser.centerId]
    )).rows[0];
    if (!r) return res.status(404).json({ error: "Bu testda PDF yuklanmagan." });
    res.json({ fileName: r.file_name, dataBase64: r.data_b64 });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/parent/test-pdf', resolveParent, async (req, res) => {
  try {
    await ensureSchema();
    const { centerId } = req.auth;
    const testId = sanitizeShort(req.query?.testId, 64);
    const r = (await pool.query(
      'SELECT file_name, data_b64 FROM test_pdfs WHERE test_id = $1 AND center_id = $2 LIMIT 1',
      [testId, centerId]
    )).rows[0];
    if (!r) return res.status(404).json({ error: "Bu testda PDF yuklanmagan." });
    res.json({ fileName: r.file_name, dataBase64: r.data_b64 });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// ---------- Test bloklash: test vaqtida ilovadan chiqqan o'quvchi ----------
const TEST_BLOCK_MESSAGE = "Siz testni topshirish vaqtida ilovadan chiqqansiz, shu sababli bu testdan bloklandingiz. Blokni faqat o'qituvchingiz ochishi mumkin.";
const TEST_LEFT_APP_REASON = "Test vaqtida ilovadan chiqildi (ilova fonga o'tdi).";

async function activeTestBlock(centerId, studentId, testId) {
  const r = await pool.query(
    'SELECT id, reason, blocked_at_epoch FROM test_blocks WHERE center_id = $1 AND student_id = $2 AND test_id = $3 AND active = TRUE LIMIT 1',
    [centerId, studentId, testId]
  );
  return r.rows[0] || null;
}

// O'quvchi testni boshlashdan oldin blok holatini so'raydi.
app.get('/api/parent/test-block', resolveParent, async (req, res) => {
  try {
    await ensureSchema();
    const { centerId, studentId } = req.auth;
    const testId = sanitizeShort(req.query?.testId, 64);
    const b = await activeTestBlock(centerId, studentId, testId);
    res.json({ blocked: !!b, reason: b ? b.reason : '', message: b ? TEST_BLOCK_MESSAGE : '' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Test vaqtida ilova fonga o'tganda ilova shu so'rovni yuboradi: o'quvchi testdan bloklanadi.
app.post('/api/parent/test-violation', resolveParent, async (req, res) => {
  try {
    await ensureSchema();
    const { centerId, studentId } = req.auth;
    const testId = sanitizeShort(req.body?.testId, 64);
    if (!testId) return res.status(400).json({ error: "Test aniqlanmadi." });
    const existing = await activeTestBlock(centerId, studentId, testId);
    if (!existing) {
      await pool.query(
        `INSERT INTO test_blocks (id, center_id, student_id, test_id, reason, blocked_at_epoch, active)
         VALUES ($1, $2, $3, $4, $5, $6, TRUE)`,
        [crypto.randomUUID(), centerId, studentId, testId, TEST_LEFT_APP_REASON, nowEpoch()]
      );
    }
    res.json({ blocked: true, reason: TEST_LEFT_APP_REASON, message: TEST_BLOCK_MESSAGE });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'qituvchi (va admin) bloklangan o'quvchilar ro'yxatini ko'radi, sababi bilan.
app.get('/api/chat/test-blocks', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const rows = (await pool.query(
      `SELECT b.id, b.student_id, b.test_id, b.reason, b.blocked_at_epoch, s.full_name, t.title
       FROM test_blocks b
       LEFT JOIN students s ON s.id = b.student_id AND s.center_id = b.center_id
       LEFT JOIN assessment_tests t ON t.id = b.test_id AND t.center_id = b.center_id
       WHERE b.center_id = $1 AND b.active = TRUE
       ORDER BY b.blocked_at_epoch DESC`,
      [req.chatUser.centerId]
    )).rows;
    res.json({
      blocks: rows.map((r) => ({
        id: r.id,
        studentId: r.student_id,
        studentName: r.full_name || "O'quvchi",
        testId: r.test_id,
        testTitle: r.title || 'Test',
        reason: r.reason,
        blockedAtEpoch: Number(r.blocked_at_epoch || 0),
      })),
    });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Blokdan faqat o'qituvchi chiqaradi (admin emas).
app.post('/api/chat/test-blocks/:id/unblock', chatAuth, async (req, res) => {
  try {
    if (req.chatUser.kind !== 'TEACHER') {
      return res.status(403).json({ error: "Blokdan faqat o'qituvchi chiqaradi." });
    }
    await ensureSchema();
    const r = await pool.query(
      `UPDATE test_blocks SET active = FALSE, unblocked_by_name = $3, unblocked_at_epoch = $4
       WHERE id = $1 AND center_id = $2 AND active = TRUE`,
      [String(req.params.id || '').slice(0, 64), req.chatUser.centerId, req.chatUser.name, nowEpoch()]
    );
    if (!r.rowCount) return res.status(404).json({ error: "Blok topilmadi yoki allaqachon ochilgan." });
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// ---------- Chat: o'quvchi <-> o'qituvchi/admin (direct) va markaz xonasi (center) ----------
const CHAT_MAX_LEN = 1000;

// Muallif aniqlash (mavjud ilova mexanizmi bo'yicha):
// - o'quvchi: x-portal-key (ota-ona kabineti kaliti)
// - admin: x-access-key (64 xonali admin kaliti) + x-center-id
// - o'qituvchi: x-teacher-uid + x-center-id (/api/center/teacher-session bilan bir xil tekshiruv)
async function chatAuth(req, res, next) {
  const authHeader = String(req.get('authorization') || '');
  if (authHeader.startsWith('Bearer ')) {
    const payload = verifyToken(authHeader.slice(7).trim());
    if (payload && payload.role === 'SUPER_ADMIN') {
      req.chatUser = {
        kind: 'SUPER',
        id: 'super',
        name: 'Super Admin',
        centerId: String(req.get('x-center-id') || '').trim().slice(0, 64),
        studentId: '',
        teacherUid: '',
      };
      return next();
    }
    if (payload && payload.role === 'TEACHER' && payload.centerId && payload.teacherUid) {
      const headerCenter = String(req.get('x-center-id') || '').trim().slice(0, 64);
      if (headerCenter !== payload.centerId) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
      try {
        await ensureSchema();
        const t = (await pool.query(
          'SELECT * FROM teachers WHERE center_id = $1 AND teacher_uid = $2 LIMIT 1',
          [payload.centerId, payload.teacherUid]
        )).rows[0];
        if (!t || t.active === false) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
        req.chatUser = {
          kind: 'TEACHER',
          id: t.id,
          name: t.full_name || "O'qituvchi",
          centerId: payload.centerId,
          studentId: '',
          teacherUid: payload.teacherUid,
        };
        return next();
      } catch (err) {
        return res.status(500).json({ error: err.message });
      }
    }
  }
  const pk = String(req.get('x-portal-key') || '').trim();
  if (pk) {
    const found = await studentByPortalKey(pk).catch(() => null);
    if (!found) return res.status(401).json({ error: "Login yoki kirish kodi noto'g'ri." });
    req.chatUser = {
      kind: 'PARENT',
      id: found.student.id,
      name: found.student.full_name || "O'quvchi",
      centerId: found.student.center_id,
      studentId: found.student.id,
      teacherUid: '',
    };
    return next();
  }
  const centerId = String(req.get('x-center-id') || req.query.centerId || '').trim().slice(0, 64);
  if (!centerId) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
  try {
    await ensureSchema();
    const adminKey = String(req.get('x-access-key') || '').trim();
    if (/^[a-f0-9]{64}$/.test(adminKey)) {
      const allowed = (await pool.query(
        `SELECT id FROM centers WHERE id = $1 AND (
           admin_code_hash = $2 OR EXISTS (
             SELECT 1 FROM admin_portals WHERE admin_key = $2 AND center_id = $1 AND active = TRUE
           ))
         LIMIT 1`,
        [centerId, adminKey]
      )).rows[0];
      if (!allowed) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
      req.chatUser = { kind: 'ADMIN', id: 'admin', name: 'Administrator', centerId, studentId: '', teacherUid: '' };
      return next();
    }
    // Faqat admin kaliti yoki ustoz tokeni qabul qilinadi (x-teacher-uid endi ishonchli emas)
    return res.status(401).json({ error: "Kirish ruxsati yo'q." });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
}

// Faqat o'qituvchi yoki admin (o'quvchi emas).
function chatStaffOnly(req, res, next) {
  if (!req.chatUser || req.chatUser.kind === 'PARENT') {
    return res.status(403).json({ error: "Bu amal faqat o'qituvchi yoki admin uchun." });
  }
  next();
}

// Super Admin kanali: har bir foydalanuvchining o'z kaliti.
function platformKeyFor(user) {
  if (user.kind === 'PARENT') return `PARENT:${user.studentId}`;
  if (user.kind === 'TEACHER') return `TEACHER:${user.id}`;
  if (user.kind === 'ADMIN') return `ADMIN:${user.centerId}`;
  return '';
}

// Qaysi suhbatga kirish mumkinligini tekshiradi. Qaytaradi: { ok, student? } yoki { ok:false, status, error }.
async function chatCheckAccess(user, channel, studentId) {
  if (channel === 'center') return { ok: true };
  if (channel === 'peer') {
    if (user.kind !== 'PARENT') return { ok: false, status: 403, error: "Bu kanal faqat o'quvchilar uchun." };
    const other = String(studentId || '').trim().slice(0, 64);
    if (!other || other === user.studentId) return { ok: false, status: 400, error: "Sinfdosh tanlanmagan." };
    const found = (await pool.query('SELECT id FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [other, user.centerId])).rows[0];
    if (!found) return { ok: false, status: 404, error: "O'quvchi topilmadi." };
    const pair = [user.studentId, other].sort();
    return { ok: true, threadKey: `peer:${pair[0]}|${pair[1]}` };
  }
  if (channel === 'platform') {
    if (user.kind === 'SUPER') {
      const key = String(studentId || '').trim().slice(0, 120);
      if (!key) return { ok: false, status: 400, error: "Suhbat tanlanmagan." };
      if (!user.centerId) return { ok: false, status: 400, error: "Markaz tanlanmagan." };
      return { ok: true, threadKey: key };
    }
    const key = platformKeyFor(user);
    if (!key) return { ok: false, status: 403, error: "Bu kanal sizga ochiq emas." };
    return { ok: true, threadKey: key };
  }
  if (channel !== 'direct') return { ok: false, status: 400, error: "Kanal noto'g'ri." };
  const targetId = user.kind === 'PARENT' ? user.studentId : String(studentId || '').trim();
  if (!targetId) return { ok: false, status: 400, error: "O'quvchi tanlanmagan." };
  const st = (await pool.query('SELECT * FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [targetId, user.centerId])).rows[0];
  if (!st) return { ok: false, status: 404, error: "O'quvchi topilmadi." };
  if (user.kind === 'PARENT') return { ok: true, student: st };
  if (user.kind === 'ADMIN') return { ok: true, student: st };
  if (user.kind === 'TEACHER' && st.teacher_uid && st.teacher_uid === user.teacherUid) return { ok: true, student: st };
  return { ok: false, status: 403, error: "Bu o'quvchi bilan yozishish ruxsat etilmagan." };
}

function chatRowToJson(r, user) {
  return {
    mine: !!user && r.sender_kind === user.kind && r.sender_id === user.id,
    id: r.id,
    channel: r.channel,
    studentId: r.thread_student_id,
    senderKind: r.sender_kind,
    senderId: r.sender_id,
    senderName: r.sender_name,
    body: r.body,
    kind: r.kind || 'TEXT',
    // Ko'k belgi: Super Admin xabarlari yoki yuboruvchiga qo'yilgan galichka (hamma uchun ko'rinadi).
    verified: r.sender_kind === 'SUPER' || r._verified === true,
    media: r.kind && r.kind !== 'TEXT' ? (r.media || '') : '',
    createdAtEpoch: Number(r.created_at_epoch || 0),
  };
}

const CHAT_KINDS = new Set(['TEXT', 'GIFT', 'STICKER', 'VOICE', 'IMAGE']);
const CHAT_MAX_IMAGE_B64 = 900000; // ~675 KB rasm (siqilgan JPEG)
const CHAT_MAX_VOICE_B64 = 600000; // ~450 KB audio
const CHAT_MAX_STICKER_LEN = 40;

function chatNormalizeBody(raw) {
  const text = String(raw || '').replace(/\r/g, '').trim();
  if (!text) return { error: "Xabar bo'sh bo'lmasin." };
  if (text.length > CHAT_MAX_LEN) return { error: `Xabar ${CHAT_MAX_LEN} belgidan oshmasin.` };
  return { text };
}

// Xabar yuboruvchilarining rasmi va ko'k belgisi: "KIND:id" kaliti bo'yicha.
async function profilesFor(centerId, rows) {
  const out = {};
  for (const r of rows) {
    const key = `${r.sender_kind}:${r.sender_id}`;
    if (!out[key]) out[key] = { avatar: '', verified: r.sender_kind === 'SUPER' };
  }
  const studentIds = rows.filter((r) => r.sender_kind === 'PARENT').map((r) => r.sender_id);
  const teacherIds = rows.filter((r) => r.sender_kind === 'TEACHER').map((r) => r.sender_id);
  if (studentIds.length) {
    const found = (await pool.query(
      'SELECT id, avatar, verified FROM students WHERE center_id = $1 AND id = ANY($2::text[])', [centerId, studentIds]
    )).rows;
    for (const x of found) out[`PARENT:${x.id}`] = { avatar: x.avatar || '', verified: !!x.verified };
  }
  if (teacherIds.length) {
    const found = (await pool.query(
      'SELECT id, avatar, verified FROM teachers WHERE center_id = $1 AND id = ANY($2::text[])', [centerId, teacherIds]
    )).rows;
    for (const x of found) out[`TEACHER:${x.id}`] = { avatar: x.avatar || '', verified: !!x.verified };
  }
  return out;
}

// Oxirgi xabarlar (eng eskisidan yangisigacha).
// Qurilma FCM tokenini saqlash (bildirishnoma uchun). Super Admin uchun shart emas.
app.post('/api/push/token', chatAuth, async (req, res) => {
  try {
    await ensureSchema();
    const u = req.chatUser;
    if (u.kind === 'SUPER') return res.json({ ok: true, skipped: true });
    const token = String(req.body?.token || '').trim();
    if (!token || token.length > 512) return res.status(400).json({ error: "Bildirishnoma kaliti noto'g'ri." });
    await pool.query(
      `INSERT INTO push_tokens (token, center_id, subject_kind, subject_id, updated_at_epoch)
       VALUES ($1, $2, $3, $4, $5)
       ON CONFLICT (token) DO UPDATE SET center_id = EXCLUDED.center_id, subject_kind = EXCLUDED.subject_kind,
         subject_id = EXCLUDED.subject_id, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [token, u.centerId, u.kind, u.id, Date.now()]
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// FCM v1 yuborish. FIREBASE_SERVICE_ACCOUNT_JSON env yo'q bo'lsa hech narsa qilmaydi.
let fcmServiceAccount = null;
let fcmAccessCache = { token: '', exp: 0 };
function loadFcmServiceAccount() {
  if (fcmServiceAccount !== null) return fcmServiceAccount;
  try {
    fcmServiceAccount = process.env.FIREBASE_SERVICE_ACCOUNT_JSON ? JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT_JSON) : false;
  } catch (_) {
    fcmServiceAccount = false;
  }
  return fcmServiceAccount;
}
async function fcmAccessToken(sa) {
  if (fcmAccessCache.token && fcmAccessCache.exp > Date.now() + 60000) return fcmAccessCache.token;
  const now = Math.floor(Date.now() / 1000);
  const b64 = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');
  const unsigned = `${b64({ alg: 'RS256', typ: 'JWT' })}.${b64({
    iss: sa.client_email,
    scope: 'https://www.googleapis.com/auth/firebase.messaging',
    aud: 'https://oauth2.googleapis.com/token',
    iat: now,
    exp: now + 3600,
  })}`;
  const signature = crypto.createSign('RSA-SHA256').update(unsigned).sign(sa.private_key, 'base64url');
  const res = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${unsigned}.${signature}` }),
  });
  if (!res.ok) throw new Error('FCM kirish tokeni olinmadi.');
  const data = await res.json();
  fcmAccessCache = { token: data.access_token, exp: Date.now() + (Number(data.expires_in) || 3600) * 1000 };
  return fcmAccessCache.token;
}
// Berilgan tokenlar ro'yxatiga bildirishnoma yuboradi (FCM v1). Yaroqsiz tokenlar o'chiriladi.
async function sendPushToTokens(rows, { title, body, data = {} }) {
  const sa = loadFcmServiceAccount();
  if (!sa) console.warn('[push] FIREBASE_SERVICE_ACCOUNT_JSON yaroqsiz yoki yo\'q — bildirishnoma yuborilmadi');
  if (!sa || !rows.length) return { sent: 0, total: rows.length, errors: sa ? [] : ['FIREBASE_SERVICE_ACCOUNT_JSON yaroqsiz'] };
  const accessToken = await fcmAccessToken(sa);
  const url = `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`;
  // FCM data qiymatlari faqat satr bo'lishi shart.
  const dataStrings = Object.fromEntries(Object.entries(data).map(([k, v]) => [k, String(v ?? '')]));
  let sent = 0;
  const errors = [];
  await Promise.all(rows.map(async ({ token }) => {
    const res = await fetch(url, {
      method: 'POST',
      headers: { authorization: `Bearer ${accessToken}`, 'content-type': 'application/json' },
      body: JSON.stringify({
        message: {
          token,
          notification: { title: String(title).slice(0, 120), body: String(body).slice(0, 240) },
          data: dataStrings,
          android: { priority: 'HIGH', notification: { channel_id: 'talim_chat_v1' } },
        },
      }),
    });
    if (res.ok) sent++;
    else {
      const detail = (await res.text().catch(() => '')).slice(0, 300);
      console.warn(`[push] yuborilmadi status=${res.status} ${detail}`);
      errors.push(`status=${res.status}`);
      if (res.status === 404) await pool.query('DELETE FROM push_tokens WHERE token = $1', [token]).catch(() => {});
    }
  }));
  console.log(`[push] yuborildi=${sent}/${rows.length}`);
  return { sent, total: rows.length, errors: errors.slice(0, 5) };
}

// Markazdagi (ixtiyoriy: bitta kind) qurilmalarga bildirishnoma yuboradi.
async function sendPushToCenter(centerId, { title, body, kind = '' }) {
  const rows = (await pool.query(
    'SELECT token FROM push_tokens WHERE center_id = $1 AND ($2 = \'\' OR subject_kind = $2)', [centerId, kind]
  )).rows;
  return sendPushToTokens(rows, { title, body, data: { kind } });
}

// Admin: bildirishnoma zanjirini sinash (markaz qurilmalariga test xabari va natija)
// Admin: bugungi natijalarni 0 qilish. Ma'lumot o'chirilmaydi; ota-ona kabinetida hisob shu vaqtdan boshlanadi.
app.post('/api/center/results-reset', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const centerId = String(req.body?.centerId || '').trim();
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const now = nowEpoch();
    await pool.query('UPDATE centers SET results_reset_epoch = $1 WHERE id = $2', [now, centerId]);
    res.json({ ok: true, resetAt: now });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/push-test', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const centerId = String(req.body?.centerId || '').trim();
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const result = await sendPushToCenter(centerId, {
      title: 'Test bildirishnoma',
      body: "Bu sinov xabari. Ko'rinsa, bildirishnomalar ishlayapti.",
      kind: ''
    });
    if (result.total === 0) {
      return res.json({ ...result, message: "Markazda ro'yxatdan o'tgan qurilma yo'q. Ilovani ochib kiring." });
    }
    res.json({ ...result, message: `${result.sent} ta qurilmaga yuborildi (jami ${result.total}).` });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Talaba ota-onalari qurilmalariga bildirishnoma. Kechasi (jim soat) "score" va "payment"
// xabarlari navbatga qo'yiladi va ertalab 08:00 da yuboriladi. O'chirib qo'yilgan turlar yuborilmaydi.
// Sokin soatlarda ham bildirishnoma darhol yuboriladi (navbatga qo'yilmaydi). Ota-ona o'chirgan turlar baribir yuborilmaydi.
const PUSH_QUIET_KINDS = new Set();
function pushToStudentParents(centerId, studentIds, title, body, kind) {
  const ids = [...new Set((studentIds || []).map(String).filter(Boolean))];
  if (!ids.length) return;
  if (!loadFcmServiceAccount()) {
    console.warn(`[push] o'tkazib yuborildi (FCM sozlanmagan) kind=${kind}`);
    return;
  }
  const hour = tashkentNow().hour;
  if (PUSH_QUIET_KINDS.has(kind) && (hour >= 22 || hour < 8)) {
    pool.query(
      'INSERT INTO pending_pushes (center_id, student_ids, title, body, kind, created_at_epoch) VALUES ($1,$2,$3,$4,$5,$6)',
      [centerId, ids.join(','), title, body, kind, Date.now()]
    ).catch((e) => console.error('[push] navbatga qo\'yilmadi:', e.message));
    return;
  }
  sendParentPush(centerId, ids, title, body, kind);
}

function sendParentPush(centerId, ids, title, body, kind) {
  pool.query(
    `SELECT t.token FROM push_tokens t
      WHERE t.center_id = $1 AND t.subject_kind = 'PARENT' AND t.subject_id = ANY($2::text[])
        AND NOT EXISTS (SELECT 1 FROM parent_push_optout o
                         WHERE o.center_id = t.center_id AND o.student_id = t.subject_id AND o.kind = $3)`,
    [centerId, ids, kind]
  )
    .then((r) => {
      if (!r.rows.length) console.warn(`[push] ota-ona tokeni topilmadi kind=${kind} ids=${ids.join(',')}`);
      return sendPushToTokens(r.rows, { title, body, data: { kind, centerId } });
    })
    .catch((e) => console.error('[push] ota-ona:', e.message));
}

// Yangi chat xabari uchun qabul qiluvchilarni aniqlab, ularga bildirishnoma yuboradi.
// Yuboruvchining o'zi hech qachon bildirishnoma olmaydi. Xato bo'lsa xabar yuborilishiga ta'sir qilmaydi.
async function notifyChatRecipients(user, channel, threadKey, text) {
  if (!loadFcmServiceAccount()) return { sent: 0, skipped: true };
  const centerId = user.centerId;
  let targets = null; // null = markazdagi hamma qurilmalar
  if (channel === 'direct') {
    const st = (await pool.query('SELECT teacher_uid FROM students WHERE id = $1 AND center_id = $2', [threadKey, centerId])).rows[0];
    targets = [{ kind: 'PARENT', id: threadKey }, { kind: 'ADMIN', id: null }];
    if (st?.teacher_uid) {
      const ts = (await pool.query('SELECT id FROM teachers WHERE center_id = $1 AND teacher_uid = $2', [centerId, st.teacher_uid])).rows;
      for (const t of ts) targets.push({ kind: 'TEACHER', id: t.id });
    }
  } else if (channel === 'peer') {
    const other = String(threadKey).replace(/^peer:/, '').split('|').find((x) => x !== user.studentId);
    if (!other) return { sent: 0 };
    targets = [{ kind: 'PARENT', id: other }];
  } else if (channel === 'platform') {
    // Qo'llab-quvvatlash: faqat Super Admin javoblari bildirishnoma yuboradi.
    if (user.kind !== 'SUPER') return { sent: 0 };
    const idx = String(threadKey).indexOf(':');
    if (idx <= 0) return { sent: 0 };
    const kind = threadKey.slice(0, idx);
    const id = threadKey.slice(idx + 1);
    targets = [{ kind, id: kind === 'ADMIN' ? null : id }];
  }
  const rows = (await pool.query('SELECT token, subject_kind, subject_id FROM push_tokens WHERE center_id = $1', [centerId])).rows;
  const recipients = rows.filter((r) => {
    if (r.subject_kind === user.kind && r.subject_id === user.id) return false;
    return targets === null || targets.some((t) => t.kind === r.subject_kind && (t.id === null || t.id === r.subject_id));
  });
  const title = channel === 'platform'
    ? "Qo'llab-quvvatlash xizmati"
    : (channel === 'center' ? `Markaz chati: ${user.name}` : user.name);
  return sendPushToTokens(recipients, {
    title,
    body: text,
    data: { channel, threadId: channel === 'center' ? '' : threadKey },
  });
}

app.get('/api/chat/messages', chatAuth, async (req, res) => {
  try {
    await ensureSchema();
    const user = req.chatUser;
    const channel = String(req.query.channel || 'center');
    const access = await chatCheckAccess(user, channel, req.query.studentId);
    if (!access.ok) return res.status(access.status).json({ error: access.error });
    const threadId = channel === 'direct'
      ? (user.kind === 'PARENT' ? user.studentId : String(req.query.studentId || ''))
      : ((channel === 'platform' || channel === 'peer') ? access.threadKey : '');
    const sinceEpoch = Number(req.query.since || 0) || 0;
    const rows = (await pool.query(
      `SELECT * FROM chat_messages
       WHERE center_id = $1 AND channel = $2 AND thread_student_id = $3 AND created_at_epoch > $4
       ORDER BY created_at_epoch DESC LIMIT 100`,
      [user.centerId, channel, threadId, sinceEpoch]
    )).rows;
    // Galichka har doim yangilangan holda chiqsin: yuboruvchilar bazadagi belgisi bilan birga qaytadi.
    const flags = rows.length ? await profilesFor(user.centerId, rows) : {};
    const messages = rows.reverse().map((r) => chatRowToJson(
      { ...r, _verified: flags[`${r.sender_kind}:${r.sender_id}`]?.verified === true }, user
    ));
    const profiles = req.query.profiles === '1' ? flags : undefined;
    res.json({ messages, profiles });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'quvchilar o'rtasidagi suhbatlar (kalit: peer:<id1>|<id2>, id'lar tartibda).
async function peerThreadsFor(u) {
  if (u.kind !== 'PARENT' || !u.studentId) return [];
  const me = u.studentId;
  const rows = (await pool.query(
    `SELECT DISTINCT ON (thread_student_id) thread_student_id AS key, body, sender_kind, sender_id, sender_name, created_at_epoch AS at
     FROM chat_messages WHERE center_id = $1 AND channel = 'peer' AND thread_student_id LIKE 'peer:%'
     ORDER BY thread_student_id, created_at_epoch DESC`,
    [u.centerId]
  )).rows;
  const mine = rows.map((r) => {
    const parts = r.key.slice(5).split('|');
    return { r, other: parts.find((x) => x !== me), includes: parts.includes(me) };
  }).filter((x) => x.includes && x.other);
  if (!mine.length) return [];
  const blockedKeys = new Set((await pool.query(
    "SELECT thread_key FROM chat_thread_blocks WHERE center_id = $1 AND thread_key LIKE 'peer:%'", [u.centerId]
  )).rows.map((x) => x.thread_key));
  const ids = mine.map((x) => x.other);
  const people = new Map((await pool.query(
    'SELECT id, full_name, avatar, verified FROM students WHERE center_id = $1 AND id = ANY($2::text[])', [u.centerId, ids]
  )).rows.map((x) => [x.id, x]));
  return mine.map(({ r, other }) => ({
    key: r.key,
    studentId: other,
    title: people.get(other)?.full_name || "O'quvchi",
    avatar: people.get(other)?.avatar || '',
    verified: !!people.get(other)?.verified,
    blocked: blockedKeys.has(r.key),
    last: {
      body: r.body,
      senderName: r.sender_name,
      mine: r.sender_kind === 'PARENT' && r.sender_id === me,
      at: Number(r.at || 0),
    },
  }));
}

// Chatlar ro'yxati: markaz, shaxsiy suhbat va (xodim uchun) o'quvchilar bo'yicha oxirgi xabar.
app.get('/api/chat/threads', chatAuth, async (req, res) => {
  try {
    await ensureSchema();
    const u = req.chatUser;
    const lastCols = `m.body AS last_body, m.sender_kind AS last_kind, m.sender_id AS last_sender_id,
      m.sender_name AS last_name, m.created_at_epoch AS last_at`;
    const lastOf = (r) => {
      if (!r || r.last_at == null) return null;
      return {
        body: r.last_body,
        senderName: r.last_name,
        mine: r.last_kind === u.kind && r.last_sender_id === u.id,
        at: Number(r.last_at || 0),
      };
    };
    const blockRows = (await pool.query('SELECT thread_key FROM chat_thread_blocks WHERE center_id = $1', [u.centerId])).rows;
    const blockedKeys = new Set(blockRows.map((r) => r.thread_key));
    const platformKey = platformKeyFor(u);
    const platformRow = platformKey ? (await pool.query(
      `SELECT body AS last_body, sender_kind AS last_kind, sender_id AS last_sender_id,
         sender_name AS last_name, created_at_epoch AS last_at
       FROM chat_messages WHERE center_id = $1 AND channel = 'platform' AND thread_student_id = $2
       ORDER BY created_at_epoch DESC LIMIT 1`,
      [u.centerId, platformKey]
    )).rows[0] : null;
    const centerInfo = (await pool.query('SELECT verified FROM centers WHERE id = $1 LIMIT 1', [u.centerId])).rows[0];
    const centerVerified = !!(centerInfo && centerInfo.verified);
    const centerRow = (await pool.query(
      `SELECT body AS last_body, sender_kind AS last_kind, sender_id AS last_sender_id,
         sender_name AS last_name, created_at_epoch AS last_at
       FROM chat_messages WHERE center_id = $1 AND channel = 'center' AND thread_student_id = ''
       ORDER BY created_at_epoch DESC LIMIT 1`,
      [u.centerId]
    )).rows[0];

    if (u.kind === 'PARENT') {
      const self = (await pool.query(
        `SELECT s.id, s.full_name, ${lastCols} FROM students s
         LEFT JOIN LATERAL (
           SELECT body, sender_kind, sender_id, sender_name, created_at_epoch FROM chat_messages
           WHERE center_id = s.center_id AND channel = 'direct' AND thread_student_id = s.id
           ORDER BY created_at_epoch DESC LIMIT 1
         ) m ON TRUE
         WHERE s.id = $1 AND s.center_id = $2 LIMIT 1`,
        [u.studentId, u.centerId]
      )).rows[0];
      return res.json({
        centerVerified,
        center: lastOf(centerRow), platform: lastOf(platformRow),
        direct: lastOf(self),
        directBlocked: blockedKeys.has(`direct:${u.studentId}`),
        peers: await peerThreadsFor(u),
        students: [],
      });
    }

    const isTeacher = u.kind === 'TEACHER';
    if (isTeacher && !u.teacherUid) return res.json({ centerVerified, center: lastOf(centerRow), platform: lastOf(platformRow), direct: null, students: [] });
    const rows = (await pool.query(
      `SELECT s.id, s.full_name, s.avatar, s.verified, ${lastCols} FROM students s
       LEFT JOIN LATERAL (
         SELECT body, sender_kind, sender_id, sender_name, created_at_epoch FROM chat_messages
         WHERE center_id = s.center_id AND channel = 'direct' AND thread_student_id = s.id
         ORDER BY created_at_epoch DESC LIMIT 1
       ) m ON TRUE
       WHERE s.center_id = $1 AND ($2::boolean = FALSE OR s.teacher_uid = $3)
       ORDER BY m.created_at_epoch DESC NULLS LAST, s.full_name ASC`,
      [u.centerId, isTeacher, u.teacherUid]
    )).rows;
    res.json({
      centerVerified,
      center: lastOf(centerRow), platform: lastOf(platformRow),
      direct: null,
      students: rows.map((r) => ({ id: r.id, fullName: r.full_name, avatar: r.avatar || '', verified: !!r.verified, last: lastOf(r), blocked: blockedKeys.has(`direct:${r.id}`) })),
    });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Chatni bloklash yoki blokdan chiqarish. Markaz guruhini bloklab bo'lmaydi.
app.post('/api/chat/block', chatAuth, async (req, res) => {
  try {
    await ensureSchema();
    const user = req.chatUser;
    const channel = String(req.body?.channel || '');
    if (channel !== 'direct' && channel !== 'peer') return res.status(400).json({ error: "Faqat shaxsiy yoki sinfdosh chatini bloklash mumkin." });
    const access = await chatCheckAccess(user, channel, req.body?.studentId);
    if (!access.ok) return res.status(access.status).json({ error: access.error });
    const targetId = user.kind === 'PARENT' ? user.studentId : String(req.body.studentId || '');
    const key = channel === 'peer' ? access.threadKey : `direct:${targetId}`;
    if (req.body?.blocked === true) {
      await pool.query(
        `INSERT INTO chat_thread_blocks (center_id, thread_key, blocked_by_kind, blocked_by_name, created_at_epoch)
         VALUES ($1,$2,$3,$4,$5) ON CONFLICT (center_id, thread_key) DO NOTHING`,
        [user.centerId, key, user.kind, user.name.slice(0, 120), Date.now()]
      );
    } else {
      await pool.query('DELETE FROM chat_thread_blocks WHERE center_id = $1 AND thread_key = $2', [user.centerId, key]);
    }
    const row = (await pool.query(
      'SELECT blocked_by_name FROM chat_thread_blocks WHERE center_id = $1 AND thread_key = $2', [user.centerId, key]
    )).rows[0];
    res.json({ blocked: !!row, blockedByName: row ? row.blocked_by_name : '' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Xabar yuborish.
app.post('/api/chat/messages', chatAuth, async (req, res) => {
  try {
    await ensureSchema();
    const user = req.chatUser;
    const channel = String(req.body?.channel || 'center');
    const access = await chatCheckAccess(user, channel, req.body?.studentId);
    if (!access.ok) return res.status(access.status).json({ error: access.error });
    const kind = String(req.body?.kind || 'TEXT').toUpperCase();
    if (!CHAT_KINDS.has(kind)) return res.status(400).json({ error: "Xabar turi noto'g'ri." });
    let text = '';
    let media = '';
    if (kind === 'VOICE') {
      media = String(req.body?.media || '');
      if (!media || media.length > CHAT_MAX_VOICE_B64) return res.status(400).json({ error: "Ovozli xabar juda uzun yoki bo'sh." });
      text = String(req.body?.body || '').slice(0, 60) || 'Ovozli xabar';
    } else if (kind === 'IMAGE') {
      media = String(req.body?.media || '');
      if (!media || media.length > CHAT_MAX_IMAGE_B64) return res.status(400).json({ error: "Rasm bo'sh yoki juda katta." });
      text = String(req.body?.body || '').slice(0, 60) || 'Rasm';
    } else if (kind === 'GIFT' || kind === 'STICKER') {
      text = String(req.body?.body || '').trim().slice(0, 60);
      media = String(req.body?.media || '').trim().slice(0, CHAT_MAX_STICKER_LEN);
      if (!media) return res.status(400).json({ error: "Sovg'a yoki stiker tanlanmagan." });
    } else {
      const body = chatNormalizeBody(req.body?.body);
      if (body.error) return res.status(400).json({ error: body.error });
      text = body.text;
    }
    const threadId = channel === 'direct'
      ? (user.kind === 'PARENT' ? user.studentId : String(req.body.studentId || ''))
      : ((channel === 'platform' || channel === 'peer') ? access.threadKey : '');
    const blockKey = channel === 'direct' ? `direct:${threadId}` : (channel === 'peer' ? access.threadKey : 'center');
    const blocked = (await pool.query(
      'SELECT blocked_by_name FROM chat_thread_blocks WHERE center_id = $1 AND thread_key = $2', [user.centerId, blockKey]
    )).rows[0];
    if (blocked) return res.status(403).json({ error: `Bu chat bloklangan (${blocked.blocked_by_name}). Xabar yuborib bo'lmaydi.` });
    const id = `msg_${crypto.randomUUID().replace(/-/g, '').slice(0, 20)}`;
    const now = Date.now();
    await pool.query(
      `INSERT INTO chat_messages (id, center_id, channel, thread_student_id, sender_kind, sender_id, sender_name, body, created_at_epoch, kind, media)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11)`,
      [id, user.centerId, channel, threadId, user.kind, user.id, user.name.slice(0, 120), text, now, kind, media]
    );
    // Qabul qiluvchilarga bildirishnoma (javobni kutmaydi).
    notifyChatRecipients(user, channel, threadId || access.threadKey || '', text).catch((e) => console.error('[push] xato:', e.message));
    const senderFlags = await profilesFor(user.centerId, [{ sender_kind: user.kind, sender_id: user.id }]);
    const sentRow = { id, channel, thread_student_id: threadId, sender_kind: user.kind, sender_id: user.id, sender_name: user.name, body: text, kind, media, created_at_epoch: now };
    res.status(201).json({
      message: chatRowToJson({ ...sentRow, _verified: senderFlags[`${user.kind}:${user.id}`]?.verified === true }, user),
    });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'qituvchi/admin uchun: o'z o'quvchilari ro'yxati (admin uchun markazning hammasi).
app.get('/api/chat/students', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const u = req.chatUser;
    const isTeacher = u.kind === 'TEACHER';
    if (isTeacher && !u.teacherUid) return res.json({ students: [] });
    const rows = (await pool.query(
      `SELECT id, full_name, teacher_uid FROM students
       WHERE center_id = $1 AND ($2::boolean = FALSE OR teacher_uid = $3)
       ORDER BY full_name ASC`,
      [u.centerId, isTeacher, u.teacherUid]
    )).rows;
    res.json({ students: rows.map((r) => ({ id: r.id, fullName: r.full_name })) });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/chat/broadcast', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const u = req.chatUser;
    const body = chatNormalizeBody(req.body?.body);
    if (body.error) return res.status(400).json({ error: body.error });
    const isTeacher = u.kind === 'TEACHER';
    const students = (await pool.query(
      `SELECT id FROM students WHERE center_id = $1 AND ($2::boolean = FALSE OR teacher_uid = $3)`,
      [u.centerId, isTeacher, u.teacherUid]
    )).rows;
    const now = Date.now();
    for (let i = 0; i < students.length; i++) {
      const id = `msg_${crypto.randomUUID().replace(/-/g, '').slice(0, 20)}`;
      await pool.query(
        `INSERT INTO chat_messages (id, center_id, channel, thread_student_id, sender_kind, sender_id, sender_name, body, created_at_epoch)
         VALUES ($1,$2,'direct',$3,$4,$5,$6,$7,$8)`,
        [id, u.centerId, students[i].id, u.kind, u.id, u.name.slice(0, 120), body.text, now + i]
      );
    }
    res.status(201).json({ sent: students.length });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super Admin: barcha foydalanuvchilar ro'yxati va oxirgi xabar.
app.get('/api/super-admin/chat/users', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const centers = (await pool.query('SELECT id, name FROM centers ORDER BY name ASC')).rows;
    const centerName = new Map(centers.map((c) => [c.id, c.name]));
    const teachers = (await pool.query('SELECT id, center_id, full_name, verified, avatar FROM teachers ORDER BY full_name ASC')).rows;
    const students = (await pool.query('SELECT id, center_id, full_name, verified, avatar FROM students ORDER BY full_name ASC')).rows;
    const lastRows = (await pool.query(
      `SELECT DISTINCT ON (thread_student_id) thread_student_id AS key, body, sender_kind, created_at_epoch
       FROM chat_messages WHERE channel = 'platform'
       ORDER BY thread_student_id, created_at_epoch DESC`
    )).rows;
    const lastByKey = new Map(lastRows.map((r) => [r.key, r]));
    const users = [];
    const push = (key, kind, centerId, name, verified, avatar) => {
      const l = lastByKey.get(key);
      users.push({
        key,
        kind,
        centerId,
        centerName: centerName.get(centerId) || '',
        name,
        verified: !!verified,
        avatar: avatar || '',
        last: l ? { body: l.body, mine: l.sender_kind === 'SUPER', at: Number(l.created_at_epoch || 0) } : null,
      });
    };
    for (const c of centers) push(`ADMIN:${c.id}`, 'ADMIN', c.id, `${c.name} — administrator`);
    for (const t of teachers) push(`TEACHER:${t.id}`, 'TEACHER', t.center_id, t.full_name || "O'qituvchi", t.verified, t.avatar);
    for (const st of students) push(`PARENT:${st.id}`, 'PARENT', st.center_id, st.full_name || "O'quvchi", st.verified, st.avatar);
    res.json({ users });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super Admin: alohida o'quvchi yoki o'qituvchiga ko'k belgi qo'yish/olib tashlash.
app.post('/api/super-admin/users/verify', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const key = String(req.body?.key || '');
    const verified = req.body?.verified === true;
    const [kind, id] = [key.slice(0, key.indexOf(':')), key.slice(key.indexOf(':') + 1)];
    if (!id) return res.status(400).json({ error: "Foydalanuvchi noto'g'ri." });
    if (kind === 'PARENT') {
      await pool.query('UPDATE students SET verified = $1 WHERE id = $2', [verified, id]);
    } else if (kind === 'TEACHER') {
      await pool.query('UPDATE teachers SET verified = $1 WHERE id = $2', [verified, id]);
    } else {
      return res.status(400).json({ error: "Bu foydalanuvchini belgilab bo'lmaydi." });
    }
    res.json({ ok: true, verified });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super Admin: hammaga bir xil xabar (har bir foydalanuvchining Super Admin kanaliga).
app.post('/api/super-admin/chat/broadcast', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const body = chatNormalizeBody(req.body?.body);
    if (body.error) return res.status(400).json({ error: body.error });
    const targets = [];
    for (const c of (await pool.query('SELECT id FROM centers')).rows) targets.push([c.id, `ADMIN:${c.id}`]);
    for (const t of (await pool.query('SELECT id, center_id FROM teachers')).rows) targets.push([t.center_id, `TEACHER:${t.id}`]);
    for (const st of (await pool.query('SELECT id, center_id FROM students')).rows) targets.push([st.center_id, `PARENT:${st.id}`]);
    const now = Date.now();
    for (let i = 0; i < targets.length; i++) {
      const id = `msg_${crypto.randomUUID().replace(/-/g, '').slice(0, 20)}`;
      await pool.query(
        `INSERT INTO chat_messages (id, center_id, channel, thread_student_id, sender_kind, sender_id, sender_name, body, created_at_epoch, kind, media)
         VALUES ($1,$2,'platform',$3,'SUPER','super','Super Admin',$4,$5,'TEXT','')`,
        [id, targets[i][0], targets[i][1], body.text, now + i]
      );
    }
    res.status(201).json({ sent: targets.length });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'quvchi profili: bio va rasm. Faqat o'quvchi o'z kaliti bilan o'zgartiradi.
app.get('/api/student/profile', async (req, res) => {
  try {
    await ensureSchema();
    const found = await studentByPortalKey(String(req.get('x-portal-key') || '').trim());
    if (!found) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const st = found.student;
    res.json({ fullName: st.full_name || '', bio: st.bio || '', avatar: st.avatar || '' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.put('/api/student/profile', async (req, res) => {
  try {
    await ensureSchema();
    const found = await studentByPortalKey(String(req.get('x-portal-key') || '').trim());
    if (!found) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const bio = String(req.body?.bio ?? '').replace(/\r/g, '').trim().slice(0, 160);
    const avatar = req.body?.avatar == null ? null : String(req.body.avatar);
    if (avatar !== null && avatar.length > 200000) return res.status(400).json({ error: "Rasm juda katta." });
    if (avatar === null) {
      await pool.query('UPDATE students SET bio = $1 WHERE id = $2', [bio, found.student.id]);
    } else {
      await pool.query('UPDATE students SET bio = $1, avatar = $2 WHERE id = $3', [bio, avatar, found.student.id]);
    }
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Markaz o'quvchilari qidiruvi (sinfdoshlar). Rasm va bio bilan.
app.get('/api/chat/directory', chatAuth, async (req, res) => {
  try {
    await ensureSchema();
    const u = req.chatUser;
    const q = String(req.query.q || '').trim().slice(0, 60);
    const rows = (await pool.query(
      `SELECT id, full_name, bio, avatar FROM students
       WHERE center_id = $1 AND ($2 = '' OR LOWER(full_name) LIKE '%' || LOWER($2) || '%')
       ORDER BY full_name ASC LIMIT 50`,
      [u.centerId, q]
    )).rows;
    res.json({
      students: rows.map((r) => ({ id: r.id, fullName: r.full_name, bio: r.bio || '', avatar: r.avatar || '' })),
    });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/parent/tests-key', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const portalKey = String(req.get('x-portal-key') || '').trim();
  try {
    await ensureSchema();
    const found = await studentByPortalKey(portalKey);
    if (!found) return res.status(401).json({ error: "Login yoki kirish kodi noto'g'ri." });
    const { student, center } = found;
    const tests = (await pool.query('SELECT * FROM assessment_tests WHERE center_id = $1 ORDER BY created_at_epoch DESC', [center.id])).rows
      .filter((t) => studentCanTakeTest(t, student));
    const attempts = (await pool.query(
      'SELECT * FROM test_attempts WHERE center_id = $1 AND student_id = $2 ORDER BY submitted_at_epoch DESC',
      [center.id, student.id]
    )).rows;
    const { portal_code, portal_key, teacher_uid, ...studentSafe } = student;
    const { owner_email, owner_google_sub, owner_uid, admin_uids, member_uids, ...centerSafe } = publicCenter(center);
    // Xato savollar ro'yxati talabaga yashiriladi (javob kaliti oracle orqali ochilmasligi uchun)
    const attemptsSafe = attempts.map(({ wrong_questions_json, uncertain_questions_json, ...rest }) => rest);
    res.json({ student: studentSafe, center: centerSafe, tests: tests.map(stripCorrectAnswers), attempts: attemptsSafe });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Google ID token tekshiruvi (Android'dagi web client ID bilan). Muvaffaqiyatli bo'lsa email va sub qaytadi.
const GOOGLE_WEB_CLIENT_ID = process.env.GOOGLE_WEB_CLIENT_ID
  || '644223052784-vpvttau359hisesmkunos545jqlk2dil.apps.googleusercontent.com';
async function verifyGoogleIdToken(idToken) {
  const token = String(idToken || '').trim();
  if (!token || token.length > 4096) return null;
  const res = await fetch(`https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(token)}`);
  if (!res.ok) return null;
  const data = await res.json();
  const issuerOk = data.iss === 'accounts.google.com' || data.iss === 'https://accounts.google.com';
  const verified = data.email_verified === true || data.email_verified === 'true';
  if (!issuerOk || data.aud !== GOOGLE_WEB_CLIENT_ID || !verified || !data.email || !data.sub) return null;
  return { email: String(data.email).toLowerCase(), sub: String(data.sub) };
}

// Bitta IP'dan ro'yxatdan o'tish urinishlari: soatiga ko'pi bilan 5 ta (xotirani va avtomatlashtirishni cheklash).
const REGISTER_WINDOW_MS = 60 * 60 * 1000;
const REGISTER_MAX_PER_WINDOW = 5;
const MAX_CENTERS_PER_GOOGLE_ACCOUNT = 2;
const registerHits = new Map();
function registerAttemptAllowed(ip) {
  const now = Date.now();
  const recent = (registerHits.get(ip) || []).filter((t) => now - t < REGISTER_WINDOW_MS);
  if (recent.length >= REGISTER_MAX_PER_WINDOW) {
    registerHits.set(ip, recent);
    return false;
  }
  recent.push(now);
  registerHits.set(ip, recent);
  return true;
}

app.post('/api/center/register', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const clientIp = req.ip || 'unknown';
  if (!registerAttemptAllowed(clientIp)) {
    return res.status(429).json({ error: "Juda ko'p urinish. Bir soatdan keyin qayta urinib ko'ring." });
  }
  const cleanAdmin = normalizeAdminCode(req.body?.code || '');
  const centerName = sanitizeShort(req.body?.centerName, 120);
  if (cleanAdmin.length < 6) {
    return res.status(400).json({ error: "Admin kodi kamida 6 ta belgidan iborat bo'lishi kerak." });
  }
  if (!centerName) {
    return res.status(400).json({ error: "Markaz nomini kiriting." });
  }
  // Yangi markaz faqat tasdiqlangan Google hisobi bilan yaratiladi.
  const google = await verifyGoogleIdToken(req.body?.googleIdToken).catch(() => null);
  if (!google) {
    return res.status(401).json({ error: "Yangi markaz yaratish uchun Google hisobi bilan kiring." });
  }
  const ownedCenters = (await pool.query(
    'SELECT COUNT(*)::int AS n FROM centers WHERE owner_google_sub = $1', [google.sub]
  )).rows[0]?.n || 0;
  if (ownedCenters >= MAX_CENTERS_PER_GOOGLE_ACCOUNT) {
    return res.status(403).json({ error: `Bu Google hisobida ko'pi bilan ${MAX_CENTERS_PER_GOOGLE_ACCOUNT} ta markaz ochish mumkin.` });
  }

  let client;
  try {
    await ensureSchema();
    const adminKey = computeAdminKey(cleanAdmin);
    client = await pool.connect();
    await client.query('BEGIN');
    const existing = (await client.query(
      'SELECT center_id FROM admin_portals WHERE admin_key = $1 LIMIT 1',
      [adminKey]
    )).rows[0];
    if (existing) {
      await client.query('ROLLBACK');
      return res.status(409).json({ error: "Bu Admin kodi avval ro'yxatdan o'tgan. Kirish bo'limidan foydalaning." });
    }

    const centerId = `ctr_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const ownerUid = `admin_${centerId}`;
    const now = nowEpoch();
    const members = JSON.stringify([ownerUid]);
    // Yangi markaz avtomatik BEPUL tarifga ulanadi (to'lovsiz PRO berilmaydi).
    const freeRow = (await client.query(
      'SELECT id, name, max_students FROM tariff_plans WHERE is_free = true ORDER BY active DESC, created_at_epoch ASC LIMIT 1'
    )).rows[0];
    const freePlanId = freeRow?.id || 'tariff_free';
    const freePlanName = freeRow?.name || 'FREE';
    const freeMax = Number(freeRow?.max_students || 20);
    await client.query(
      `INSERT INTO centers (
        id, owner_uid, name, member_uids, admin_uids, admin_code_hash, last_admin_key,
        test_weight, attendance_weight, homework_weight, parent_portal_enabled,
        version, created_at_epoch, updated_at_epoch, plan, plan_id, max_students, plan_expires_at_epoch,
        owner_email, owner_google_sub
      ) VALUES ($1, $2, $3, $4::jsonb, $5::jsonb, $6, $7, 50, 25, 25, TRUE, 1, $8, $8, $9, $10, $11, 0, $12, $13)`,
      [centerId, ownerUid, centerName, members, members, adminKey, adminKey, now, freePlanName, freePlanId, freeMax, google.email, google.sub]
    );
    await client.query(
      `INSERT INTO admin_portals (
        admin_key, center_id, center_name, owner_uid, active, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, TRUE, 1, $5, $5)`,
      [adminKey, centerId, centerName, ownerUid, now]
    );
    await client.query('COMMIT');

    const token = signToken({
      role: 'ADMIN',
      centerId,
      teacherUid: ownerUid,
      displayName: `${centerName} (Admin)`
    });
    return res.status(201).json({
      ok: true,
      isNew: true,
      plan: freePlanName,
      centerId,
      centerName,
      role: 'ADMIN',
      displayName: 'Administrator',
      token
    });
  } catch (err) {
    if (client) {
      try { await client.query('ROLLBACK'); } catch (_) {}
    }
    if (err.code === '23505') {
      return res.status(409).json({ error: "Bu Admin kodi allaqachon ishlatilgan." });
    }
    console.error('Center registration failed:', err);
    return res.status(500).json({ error: "Markazni ro'yxatdan o'tkazishda server xatoligi." });
  } finally {
    client?.release();
  }
});

app.post('/api/center/login', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  if (!hitLimit('center:' + req.ip, 40, LOGIN_WINDOW_MS)) return res.status(429).json({ error: TOO_MANY });
  try {
    await ensureSchema();
    const mode = String(req.body?.mode || 'ADMIN').toUpperCase();
    const code = req.body?.code || '';
    const login = req.body?.login || '';

    if (mode === 'TEACHER') {
      const cleanLogin = normalizeLogin(login);
      const cleanCode = normalizeCode(code);
      if (!cleanLogin || !cleanCode) {
        return res.status(400).json({ error: "Login va kirish kodini kiriting." });
      }
      const inviteKey = computePortalKey(cleanLogin, cleanCode);
      const tRow = (
        await pool.query(
          'SELECT * FROM teachers WHERE invite_key = $1 OR last_invite_key = $1 LIMIT 1',
          [inviteKey]
        )
      ).rows[0];
      if (!tRow) return res.status(401).json({ error: "O'qituvchi login yoki kodi noto'g'ri." });
      if (tRow.active === false) return res.status(403).json({ error: "Ushbu o'qituvchi kirishi bloklangan." });

      const cRow = (await pool.query('SELECT * FROM centers WHERE id = $1 LIMIT 1', [tRow.center_id])).rows[0];
      if (!cRow) return res.status(404).json({ error: 'Markaz topilmadi.' });
      if (String(cRow.status || 'ACTIVE').toUpperCase() === 'SUSPENDED') {
        return res.status(403).json({ error: "Markaz Super Admin tomonidan vaqtincha to'xtatilgan." });
      }
      const teacherUid = tRow.teacher_uid && !String(tRow.teacher_uid).startsWith('pending_')
        ? tRow.teacher_uid
        : `claimed_${tRow.id}`;
      // Birinchi kirishda ustozning UID'i saqlanadi (eski ilova shunday qilardi)
      const priorMembers = Array.isArray(tRow.member_uids) ? tRow.member_uids : [];
      const members = [...new Set([...priorMembers, teacherUid])];
      const nowSec = Math.floor(Date.now() / 1000);
      let saved = tRow;
      if (tRow.teacher_uid !== teacherUid) {
        saved = (await pool.query(
          `UPDATE teachers SET teacher_uid = $1, member_uids = $2::jsonb,
             version = version + 1, updated_at_epoch = $3
           WHERE id = $4 RETURNING *`,
          [teacherUid, JSON.stringify(members), nowSec, tRow.id]
        )).rows[0] || tRow;
        const groupIds = Array.isArray(tRow.assigned_group_ids) ? tRow.assigned_group_ids : [];
        try {
          await pool.query(
            `UPDATE study_groups SET teacher_uid = $1, updated_at_epoch = $2
             WHERE center_id = $3 AND (assigned_teacher_id = $4 OR id = ANY($5::text[]))`,
            [teacherUid, nowSec, cRow.id, tRow.id, groupIds.map(String)]
          );
        } catch (_e) {
          // Guruhlar yangilanmasa ham kirish davom etadi
        }
      }

      const token = signToken({
        role: 'TEACHER',
        centerId: cRow.id,
        teacherId: tRow.id,
        teacherUid,
        displayName: tRow.full_name
      });
      // Ilova uchun to'liq ustoz yozuvi (portal_code va boshqa maxfiy ustunlarsiz)
      const invite = {
        id: inviteKey,
        ownerUid: saved.owner_uid || '',
        teacherUid,
        memberUids: members,
        centerId: cRow.id,
        centerName: cRow.name || '',
        teacherRecordId: saved.id,
        fullName: saved.full_name || '',
        phone: saved.phone || '',
        subject: saved.subject || '',
        portalLogin: saved.portal_login || '',
        active: saved.active !== false,
        claimedUid: teacherUid,
        claimedEmail: saved.email || '',
        canManageStudents: saved.can_manage_students !== false,
        canManageTests: saved.can_manage_tests !== false,
        canManagePayments: saved.can_manage_payments === true,
        salaryPercent: Number(saved.salary_percent ?? 40),
        version: Number(saved.version || 1),
        createdAtEpoch: Number(saved.created_at_epoch || 0),
        updatedAtEpoch: Number(saved.updated_at_epoch || 0)
      };
      return res.json({ token, role: 'TEACHER', centerName: cRow.name, displayName: tRow.full_name, invite });
    }

    const cleanAdmin = normalizeAdminCode(code);
    if (cleanAdmin.length < 6) {
      return res.status(400).json({ error: "Admin kodi kamida 6 ta belgidan iborat bo'lishi kerak." });
    }
    const adminKey = computeAdminKey(cleanAdmin);
    const portalRow = (await pool.query('SELECT center_id FROM admin_portals WHERE admin_key = $1 LIMIT 1', [adminKey])).rows[0];
    const cRow = portalRow
      ? (await pool.query('SELECT * FROM centers WHERE id = $1 LIMIT 1', [portalRow.center_id])).rows[0]
      : (await pool.query('SELECT * FROM centers WHERE admin_code_hash = $1 LIMIT 1', [adminKey])).rows[0];

    if (!cRow) return res.status(401).json({ error: "Bunday Admin kodi topilmadi." });
    if (String(cRow.status || 'ACTIVE').toUpperCase() === 'SUSPENDED') {
      return res.status(403).json({ error: "Markaz faoliyati Super Admin tomonidan vaqtincha to'xtatilgan." });
    }
    const token = signToken({
      role: 'ADMIN',
      centerId: cRow.id,
      teacherUid: cRow.owner_uid || `admin_${cRow.id}`,
      displayName: `${cRow.name} (Admin)`
    });
    res.json({ token, role: 'ADMIN', centerId: cRow.id, centerName: cRow.name, displayName: 'Administrator' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/center/dashboard', requireRole('ADMIN', 'TEACHER'), async (req, res) => {
  try {
    await ensureSchema();
    const { role, centerId, teacherId, teacherUid } = req.auth;
    const isAdmin = role === 'ADMIN';

    const centerRow = (await pool.query('SELECT * FROM centers WHERE id = $1 LIMIT 1', [centerId])).rows[0];
    if (!centerRow) return res.status(404).json({ error: 'Markaz topilmadi.' });
    if (String(centerRow.status || 'ACTIVE').toUpperCase() === 'SUSPENDED') {
      return res.status(403).json({ error: "Markaz faoliyati to'xtatilgan." });
    }

    const [teachersRes, groupsRes, studentsRes, attRes, hwRes, testsRes, attemptsRes, payRes, notifRes, annRes] = await Promise.all([
      isAdmin ? pool.query('SELECT * FROM teachers WHERE center_id = $1 ORDER BY full_name ASC', [centerId]) : Promise.resolve({ rows: [] }),
      pool.query('SELECT * FROM study_groups WHERE center_id = $1 ORDER BY name ASC', [centerId]),
      pool.query('SELECT * FROM students WHERE center_id = $1 ORDER BY full_name ASC', [centerId]),
      pool.query('SELECT * FROM attendance_records WHERE center_id = $1 ORDER BY date DESC', [centerId]),
      pool.query('SELECT * FROM homework_records WHERE center_id = $1 ORDER BY assigned_date DESC', [centerId]),
      pool.query('SELECT * FROM assessment_tests WHERE center_id = $1 ORDER BY created_at_epoch DESC', [centerId]),
      pool.query('SELECT * FROM test_attempts WHERE center_id = $1 ORDER BY submitted_at_epoch DESC', [centerId]),
      pool.query('SELECT * FROM payment_records WHERE center_id = $1 ORDER BY payment_date DESC', [centerId]),
      pool.query('SELECT * FROM notification_records WHERE center_id = $1 ORDER BY created_at_epoch DESC LIMIT 60', [centerId]),
      pool.query('SELECT * FROM global_announcements ORDER BY created_at_epoch DESC LIMIT 5')
    ]);

    let myTeacher = null;
    if (!isAdmin && teacherId) {
      myTeacher = stripTeacherSecrets((await pool.query('SELECT * FROM teachers WHERE id = $1 LIMIT 1', [teacherId])).rows[0]);
    }
    const allowedGroupIds = myTeacher
      ? new Set([
          ...sanitizeJsonList(myTeacher.assigned_group_ids),
          ...groupsRes.rows.filter((g) => g.assigned_teacher_id === teacherId || g.teacher_uid === teacherUid).map((g) => g.id)
        ])
      : null;

    const groups = isAdmin ? groupsRes.rows : groupsRes.rows.filter((g) => allowedGroupIds.has(g.id));
    const groupSet = new Set(groups.map((g) => g.id));
    // O'qituvchi ota-ona kirish kalitini (portal_key) ko'rmaydi; admin ko'radi
    const students = (isAdmin ? studentsRes.rows : studentsRes.rows.filter((s) => groupSet.has(s.group_id) || s.teacher_uid === teacherUid))
      .map((s) => (isAdmin ? s : (({ portal_key, ...rest }) => rest)(s)));
    const studentSet = new Set(students.map((s) => s.id));

    res.json({
      role,
      center: {
        id: centerRow.id,
        name: centerRow.name,
        plan: centerRow.plan || 'PRO',
        status: centerRow.status || 'ACTIVE',
        renderPortalUrl: centerRow.render_portal_url || '',
        createdAtEpoch: Number(centerRow.created_at_epoch || 0),
        paymentDueDay: Number(centerRow.payment_due_day || 10)
      },
      myTeacher,
      teachers: teachersRes.rows,
      groups,
      students,
      attendance: attRes.rows.filter((a) => isAdmin || studentSet.has(a.student_id)),
      homework: hwRes.rows.filter((h) => isAdmin || studentSet.has(h.student_id)),
      tests: testsRes.rows.filter((t) => isAdmin || !t.group_id || groupSet.has(t.group_id) || t.teacher_uid === teacherUid),
      attempts: attemptsRes.rows.filter((a) => isAdmin || studentSet.has(a.student_id)),
      payments: payRes.rows.filter((p) => (isAdmin || myTeacher?.can_manage_payments) && (isAdmin || studentSet.has(p.student_id))),
      notifications: notifRes.rows.filter((n) => isAdmin || n.teacher_uid === teacherUid || studentSet.has(n.student_id)),
      globalAnnouncements: annRes.rows
    });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Ochilish muddati: admin ochgan kun 24 soatdan keyin avtomatik qayta muzlaydi
const JOURNAL_UNLOCK_SECONDS = 24 * 3600;

async function journalLog(centerId, date, action, actorName, reason) {
  await pool.query(
    'INSERT INTO journal_unlock_log (center_id, date, action, actor_name, reason, at_epoch) VALUES ($1,$2,$3,$4,$5,$6)',
    [centerId, date, action, actorName || '', reason || '', nowEpoch()]
  );
}

// Baho jadvali holati: bugungi kun, keyingi muzlash, ochilgan kunlar, so'rovlar va tarix
app.get('/api/center/journal/unlocks', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    const centerId = req.chatUser.centerId;
    const isAdmin = req.chatUser.kind === 'ADMIN' || req.chatUser.kind === 'SUPER';
    const today = tashkentToday();
    const now = nowEpoch();
    const [unlockRes, reqRes, histRes] = await Promise.all([
      pool.query(
        'SELECT date, reason, unlocked_by, expires_at_epoch FROM journal_unlocks WHERE center_id = $1 AND expires_at_epoch > $2 ORDER BY date DESC LIMIT 200',
        [centerId, now]
      ),
      isAdmin
        ? pool.query(
            "SELECT * FROM journal_unlock_requests WHERE center_id = $1 AND status = 'PENDING' ORDER BY created_at_epoch DESC LIMIT 100",
            [centerId]
          )
        : pool.query(
            'SELECT * FROM journal_unlock_requests WHERE center_id = $1 AND teacher_uid = $2 ORDER BY created_at_epoch DESC LIMIT 10',
            [centerId, req.chatUser.teacherUid]
          ),
      isAdmin
        ? pool.query('SELECT * FROM journal_unlock_log WHERE center_id = $1 ORDER BY at_epoch DESC LIMIT 40', [centerId])
        : Promise.resolve({ rows: [] }),
    ]);
    res.json({
      today,
      nextFreezeAt: tashkentNextMidnightEpoch(today),
      canUnlock: isAdmin,
      unlocks: unlockRes.rows,
      requests: reqRes.rows,
      history: histRes.rows,
    });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Admin: kunni ochadi (24 soatga) yoki qayta muzlatadi. Sabab ixtiyoriy, tarixga yoziladi.
app.post('/api/center/journal/unlock', chatAuth, async (req, res) => {
  if (req.chatUser.kind !== 'ADMIN' && req.chatUser.kind !== 'SUPER') {
    return res.status(403).json({ error: "Baho jadvalini faqat markaz admini ochishi mumkin." });
  }
  const date = sanitizeShort(req.body?.date, 20);
  const unlock = req.body?.unlock !== false;
  const reason = sanitizeShort(req.body?.reason, 200);
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return res.status(400).json({ error: "Sana noto'g'ri (YYYY-MM-DD)." });
  try {
    await ensureSchema();
    const centerId = req.chatUser.centerId;
    const actor = req.chatUser.name;
    if (unlock) {
      await pool.query(
        `INSERT INTO journal_unlocks (center_id, date, reason, unlocked_by, unlocked_at_epoch, expires_at_epoch)
         VALUES ($1, $2, $3, $4, $5, $6)
         ON CONFLICT (center_id, date) DO UPDATE SET reason = EXCLUDED.reason,
           unlocked_by = EXCLUDED.unlocked_by, unlocked_at_epoch = EXCLUDED.unlocked_at_epoch,
           expires_at_epoch = EXCLUDED.expires_at_epoch`,
        [centerId, date, reason, actor, nowEpoch(), nowEpoch() + JOURNAL_UNLOCK_SECONDS]
      );
      await journalLog(centerId, date, 'OCHILDI', actor, reason);
    } else {
      await pool.query('DELETE FROM journal_unlocks WHERE center_id = $1 AND date = $2', [centerId, date]);
      await journalLog(centerId, date, 'QAYTA_MUZLATILDI', actor, reason);
    }
    res.json({ ok: true, date, unlocked: unlock });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// O'qituvchi: muzlatilgan kunni ochishni so'raydi (admin tasdiqlaydi)
app.post('/api/center/journal/unlock-request', chatAuth, chatStaffOnly, async (req, res) => {
  if (req.chatUser.kind !== 'TEACHER') {
    return res.status(403).json({ error: "Bu amal faqat o'qituvchi uchun." });
  }
  const date = sanitizeShort(req.body?.date, 20);
  const reason = sanitizeShort(req.body?.reason, 200);
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return res.status(400).json({ error: "Sana noto'g'ri (YYYY-MM-DD)." });
  if (!reason) return res.status(400).json({ error: "So'rov uchun sabab yozing." });
  try {
    await ensureSchema();
    const centerId = req.chatUser.centerId;
    const frozen = await frozenJournalDates(centerId, [date]);
    if (!frozen.length) return res.status(400).json({ error: "Bu kun muzlatilmagan." });
    const id = `${centerId}_${date}_${req.chatUser.teacherUid}`.slice(0, 200);
    await pool.query(
      `INSERT INTO journal_unlock_requests (id, center_id, date, teacher_uid, teacher_name, reason, status, created_at_epoch)
       VALUES ($1,$2,$3,$4,$5,$6,'PENDING',$7)
       ON CONFLICT (id) DO UPDATE SET reason = EXCLUDED.reason, status = 'PENDING',
         teacher_name = EXCLUDED.teacher_name, created_at_epoch = EXCLUDED.created_at_epoch`,
      [id, centerId, date, req.chatUser.teacherUid, req.chatUser.name, reason, nowEpoch()]
    );
    await journalLog(centerId, date, "SO'RALDI", req.chatUser.name, reason);
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Admin: o'qituvchi so'rovini tasdiqlaydi (kun 24 soatga ochiladi) yoki rad etadi
app.post('/api/center/journal/unlock-request/decide', chatAuth, async (req, res) => {
  if (req.chatUser.kind !== 'ADMIN' && req.chatUser.kind !== 'SUPER') {
    return res.status(403).json({ error: "Faqat markaz admini qaror qabul qiladi." });
  }
  const id = sanitizeShort(req.body?.id, 200);
  const approve = req.body?.approve === true;
  if (!id) return res.status(400).json({ error: "So'rov ID kerak." });
  try {
    await ensureSchema();
    const centerId = req.chatUser.centerId;
    const actor = req.chatUser.name;
    const r = (await pool.query(
      "SELECT * FROM journal_unlock_requests WHERE id = $1 AND center_id = $2 AND status = 'PENDING' LIMIT 1",
      [id, centerId]
    )).rows[0];
    if (!r) return res.status(404).json({ error: "So'rov topilmadi yoki allaqachon hal qilingan." });
    const now = nowEpoch();
    await pool.query(
      'UPDATE journal_unlock_requests SET status = $1, decided_by = $2, decided_at_epoch = $3 WHERE id = $4',
      [approve ? 'APPROVED' : 'REJECTED', actor, now, id]
    );
    if (approve) {
      await pool.query(
        `INSERT INTO journal_unlocks (center_id, date, reason, unlocked_by, unlocked_at_epoch, expires_at_epoch)
         VALUES ($1,$2,$3,$4,$5,$6)
         ON CONFLICT (center_id, date) DO UPDATE SET reason = EXCLUDED.reason,
           unlocked_by = EXCLUDED.unlocked_by, unlocked_at_epoch = EXCLUDED.unlocked_at_epoch,
           expires_at_epoch = EXCLUDED.expires_at_epoch`,
        [centerId, r.date, r.reason, actor, now, now + JOURNAL_UNLOCK_SECONDS]
      );
    }
    await journalLog(centerId, r.date, approve ? "SO'ROV_TASDIQLANDI" : "SO'ROV_RAD_ETILDI", actor, r.teacher_name);
    res.json({ ok: true, approved: approve });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/journal/save', requireRole('ADMIN', 'TEACHER'), async (req, res) => {
  try {
    await ensureSchema();
    const { centerId, teacherUid } = req.auth;
    const studentId = sanitizeShort(req.body?.studentId, 64);
    const date = sanitizeShort(req.body?.date, 20);
    const status = sanitizeShort(req.body?.status || 'KELDI', 24).toUpperCase();
    const scoreRaw = req.body?.score;
    const score = scoreRaw === null || scoreRaw === undefined || scoreRaw === '' ? null : Math.min(100, Math.max(0, Number(scoreRaw)));

    if (!studentId || !/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      return res.status(400).json({ error: "O'quvchi yoki sana (YYYY-MM-DD) noto'g'ri." });
    }
    const stu = (await pool.query('SELECT * FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [studentId, centerId])).rows[0];
    if (!stu) return res.status(404).json({ error: "O'quvchi topilmadi." });

    const now = nowEpoch();
    const monthKey = date.slice(0, 7);
    const attId = `att_${studentId}_${date}`;
    const members = JSON.stringify(sanitizeJsonList(stu.member_uids));
    await pool.query(
      `INSERT INTO attendance_records (
        id, center_id, owner_uid, teacher_uid, member_uids, student_id, group_id, date, month_key, status, note, version, created_at_epoch, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, $5::jsonb, $6, $7, $8, $9, $10, '', 1, $11, $11)
      ON CONFLICT (id) DO UPDATE SET status = EXCLUDED.status, updated_at_epoch = EXCLUDED.updated_at_epoch, version = attendance_records.version + 1`,
      [attId, centerId, stu.owner_uid || teacherUid, teacherUid, members, studentId, stu.group_id || '', date, monthKey, status, now]
    );

    if (score !== null && Number.isFinite(score)) {
      const hwId = `hw_${studentId}_${date}`;
      const hwStatus = status === 'KELMADI' ? 'BAJARILMADI' : score >= 70 ? 'BAJARILDI' : 'QISMAN';
      await pool.query(
        `INSERT INTO homework_records (
          id, center_id, owner_uid, teacher_uid, member_uids, student_id, group_id, assigned_date, title, content, completion_status, readiness_score, teacher_comment, version, created_at_epoch, updated_at_epoch
        ) VALUES ($1, $2, $3, $4, $5::jsonb, $6, $7, $8, $9, '', $10, $11, 'Veb jurnal', 1, $12, $12)
        ON CONFLICT (id) DO UPDATE SET completion_status = EXCLUDED.completion_status, readiness_score = EXCLUDED.readiness_score, updated_at_epoch = EXCLUDED.updated_at_epoch, version = homework_records.version + 1`,
        [hwId, centerId, stu.owner_uid || teacherUid, teacherUid, members, studentId, stu.group_id || '', date, `Jurnal bahosi (${date})`, hwStatus, Math.round(score), now]
      );
    }
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/tests/create', requireRole('ADMIN', 'TEACHER'), async (req, res) => {
  try {
    await ensureSchema();
    const { centerId, teacherUid } = req.auth;
    const title = sanitizeShort(req.body?.title, 140);
    const subject = sanitizeShort(req.body?.subject || 'Umumiy', 80);
    const groupId = sanitizeShort(req.body?.groupId || '', 64);
    const durationMinutes = Math.min(360, Math.max(1, Number(req.body?.durationMinutes || 30)));
    const rawMode = String(req.body?.availabilityMode || 'DOIMIY').toUpperCase();
    const availabilityMode = rawMode === 'CHEGARALANGAN' ? 'CHEGARALANGAN' : 'DOIMIY';
    const windowStartEpoch = availabilityMode === 'CHEGARALANGAN' ? Math.max(0, Math.round(Number(req.body?.windowStartEpoch || 0))) : 0;
    const windowEndEpoch = availabilityMode === 'CHEGARALANGAN' ? Math.max(0, Math.round(Number(req.body?.windowEndEpoch || 0))) : 0;

    if (availabilityMode === 'CHEGARALANGAN' && (!windowStartEpoch || windowEndEpoch <= windowStartEpoch)) {
      return res.status(400).json({ error: "Chegaralangan test uchun boshlanish va tugash vaqtini to'g'ri kiriting." });
    }

    const rawQuestions = Array.isArray(req.body?.questions) ? req.body.questions : [];
    if (!title || rawQuestions.length === 0) {
      return res.status(400).json({ error: "Test nomi va kamida 1 ta savol kiriting." });
    }

    const questions = rawQuestions.slice(0, 150).map((q, idx) => ({
      index: idx + 1,
      text: sanitizeShort(q.text || `${idx + 1}-savol`, 400),
      optionA: sanitizeShort(q.optionA || 'A', 120),
      optionB: sanitizeShort(q.optionB || 'B', 120),
      optionC: sanitizeShort(q.optionC || 'C', 120),
      optionD: sanitizeShort(q.optionD || 'D', 120),
      optionE: sanitizeShort(q.optionE || '', 120),
      correctOption: sanitizeShort(q.correctOption || 'A', 120),
      anchorId: '',
      type: String(q.type || 'YOPIQ').toUpperCase() === 'OCHIQ' ? 'OCHIQ' : 'YOPIQ',
      points: Number(q.points || 1)
    }));

    const id = `tst_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = nowEpoch();
    const cRow = (await pool.query('SELECT owner_uid, member_uids FROM centers WHERE id = $1 LIMIT 1', [centerId])).rows[0];
    await pool.query(
      `INSERT INTO assessment_tests (
        id, center_id, owner_uid, teacher_uid, member_uids, title, subject, group_id,
        duration_minutes, question_count, questions_json, anchor_calibrated,
        availability_mode, window_start_epoch, window_end_epoch,
        version, created_at_epoch, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, $5::jsonb, $6, $7, $8, $9, $10, $11::jsonb, FALSE, $12, $13, $14, 1, $15, $15)`,
      [
        id,
        centerId,
        cRow?.owner_uid || teacherUid,
        teacherUid,
        JSON.stringify(sanitizeJsonList(cRow?.member_uids)),
        title,
        subject,
        groupId,
        durationMinutes,
        questions.length,
        JSON.stringify(questions),
        availabilityMode,
        windowStartEpoch,
        windowEndEpoch,
        now
      ]
    );
    res.json({ ok: true, id, questionCount: questions.length, availabilityMode });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/center/payments/save', requireRole('ADMIN', 'TEACHER'), async (req, res) => {
  try {
    await ensureSchema();
    const { role, centerId, teacherId, teacherUid } = req.auth;
    if (role === 'TEACHER' && teacherId) {
      const tRow = (await pool.query('SELECT can_manage_payments FROM teachers WHERE id = $1 LIMIT 1', [teacherId])).rows[0];
      if (!tRow?.can_manage_payments) {
        return res.status(403).json({ error: "To'lov kiritish huquqi faqat Admin tomonidan beriladi." });
      }
    }
    const studentId = sanitizeShort(req.body?.studentId, 64);
    const paidAmount = Math.max(0, Number(req.body?.paidAmount || 0));
    const note = sanitizeShort(req.body?.note || 'Veb portal', 200);
    const monthKey = sanitizeShort(req.body?.monthKey || new Date().toISOString().slice(0, 7), 10);
    const paymentDate = new Date().toISOString().slice(0, 10);

    const stu = (await pool.query('SELECT * FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [studentId, centerId])).rows[0];
    if (!stu) return res.status(404).json({ error: "O'quvchi topilmadi." });

    const due = Math.max(0, Number(stu.monthly_fee || 0) * (1 - Number(stu.discount_percent || 0) / 100));
    const debt = Math.max(0, due - paidAmount);
    const pType = debt <= 0.5 ? 'TOLIQ' : paidAmount > 0 ? 'QISMAN' : 'QARZDOR';
    const id = `pay_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    const now = nowEpoch();

    await pool.query(
      `INSERT INTO payment_records (
        id, center_id, owner_uid, teacher_uid, member_uids, student_id, student_name,
        month_key, monthly_fee, discount_amount, paid_amount, debt_amount, payment_date, payment_type, note,
        version, created_at_epoch, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, $5::jsonb, $6, $7, $8, $9, 0, $10, $11, $12, $13, $14, 1, $15, $15)`,
      [
        id, centerId, stu.owner_uid || teacherUid, teacherUid, JSON.stringify(sanitizeJsonList(stu.member_uids)),
        stu.id, stu.full_name, monthKey, due, paidAmount, debt, paymentDate, pType, note, now
      ]
    );
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// --- PARENT / STUDENT PORTAL ENDPOINTS ---

app.post('/api/parent/login', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  if (!hitLimit('parent:' + req.ip, 40, LOGIN_WINDOW_MS)) return res.status(429).json({ error: TOO_MANY });
  if (!hitLimit('plogin:' + String(req.body?.login || '').trim().toLowerCase().slice(0, 64), 8, LOGIN_WINDOW_MS)) return res.status(429).json({ error: TOO_MANY });
  try {
    await ensureSchema();
    const login = normalizeLogin(req.body?.login);
    const code = normalizeCode(req.body?.code);
    if (!login || !code) return res.status(400).json({ error: "Login va kirish kodini kiriting." });
    const portalKey = computePortalKey(login, code);

    let snap = (await pool.query('SELECT * FROM parent_portals WHERE portal_key = $1 LIMIT 1', [portalKey])).rows[0];
    let stu = (await pool.query('SELECT * FROM students WHERE portal_key = $1 LIMIT 1', [portalKey])).rows[0];
    if (!snap && !stu) return res.status(401).json({ error: "Login yoki kirish kodi noto'g'ri." });

    const centerId = snap?.center_id || stu?.center_id;
    const cRow = (await pool.query('SELECT * FROM centers WHERE id = $1 LIMIT 1', [centerId])).rows[0];
    if (cRow && String(cRow.status || 'ACTIVE').toUpperCase() === 'SUSPENDED') {
      return res.status(403).json({ error: "O'quv markazi vaqtincha to'xtatilgan." });
    }
    if (cRow && cRow.parent_portal_enabled === false) {
      return res.status(403).json({ error: "Ota-ona kabineti markaz administratori tomonidan o'chirilgan." });
    }

    const studentId = snap?.student_id || stu?.id;
    const groupId = stu?.group_id || '';
    const token = signToken({ role: 'PARENT', portalKey, centerId, studentId });
    // Ilova uchun to'liq snapshot: parent_portals qatori bo'lmasa, talaba va markaz ma'lumotidan yasaladi.
    const snapshotOut = snap || {
      portal_key: portalKey,
      center_id: centerId,
      center_name: cRow?.name || "Ta'lim Nazorati Markazi",
      student_id: studentId,
      student_name: stu?.full_name || '',
      group_name: stu?.group_name || '',
      subject: stu?.subject || '',
      enrolled_date: stu?.enrolled_date || '',
      portal_login: stu?.portal_login || '',
      parent_portal_enabled: cRow ? cRow.parent_portal_enabled !== false : true
    };
    res.json({ token, snapshot: snapshotOut });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// HTML test natijasi: sahifa o'quvchi KPD (x-portal-key) va javoblar ro'yxatini (answers, 0-based, -1 = javobsiz) yuboradi.
// Ball serverda html_test_keys jadvalidagi kalit bo'yicha hisoblanadi; mijoz yuborgan ball qabul qilinmaydi.
app.post('/api/public/html-test-result', async (req, res) => {
  if (!hitLimit('htmlres:' + req.ip, 60, LOGIN_WINDOW_MS)) return res.status(429).json({ error: TOO_MANY });
  try {
    await ensureSchema();
    const pk = String(req.get('x-portal-key') || '').trim();
    const found = pk ? await studentByPortalKey(pk).catch(() => null) : null;
    if (!found) return res.status(401).json({ error: "KPD noto'g'ri." });
    const stu = found.student;
    const centerId = stu.center_id;

    const testTitle = sanitizeShort(req.body?.testTitle, 160);
    if (!testTitle) return res.status(400).json({ error: "Test nomi kiritilmagan." });
    const answers = req.body?.answers;
    if (!Array.isArray(answers) || answers.length < 1 || answers.length > 500) {
      return res.status(400).json({ error: "Javoblar ro'yxati noto'g'ri." });
    }
    if (!answers.every((a) => Number.isInteger(a) && a >= -1 && a <= 20)) {
      return res.status(400).json({ error: "Javob qiymatlari noto'g'ri." });
    }

    const keyRow = (await pool.query('SELECT answers_json FROM html_test_keys WHERE test_title = $1', [testTitle])).rows[0];
    if (!keyRow) return res.status(404).json({ error: "Bu test uchun javoblar kaliti serverda topilmadi." });
    const keyArr = typeof keyRow.answers_json === 'string' ? JSON.parse(keyRow.answers_json) : keyRow.answers_json;
    if (!Array.isArray(keyArr) || answers.length !== keyArr.length) {
      return res.status(400).json({ error: "Savollar soni kalit bilan mos kelmadi." });
    }
    const total = keyArr.length;
    let correct = 0;
    for (let i = 0; i < total; i += 1) {
      if (answers[i] === Number(keyArr[i])) correct += 1;
    }

    // Bir testni bir marta topshirish (test nomi bo'yicha)
    const prev = (await pool.query(
      'SELECT COUNT(*)::int AS n FROM test_attempts WHERE center_id = $1 AND student_id = $2 AND test_title = $3',
      [centerId, stu.id, testTitle]
    )).rows[0];
    if (prev && prev.n > 0) {
      return res.status(403).json({ error: "Bu testni allaqachon topshirgansiz. Qayta topshirish uchun ustoz bilan bog'laning." });
    }

    const wrong = total - correct;
    const pct = Number(((correct / total) * 100).toFixed(1));
    const { theta, se } = estimateSingleAttemptTheta(correct, total);
    const now = nowEpoch();
    const attId = `at_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;

    await pool.query(
      `INSERT INTO test_attempts (
        id, center_id, owner_uid, teacher_uid, member_uids, attempt_key, test_id, test_title,
        student_id, group_id, mode, answers_json, correct_count, wrong_count, percentage,
        wrong_questions_json, uncertain_questions_json, rasch_theta, rasch_se, submitted_at_epoch,
        version, created_at_epoch, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, $5::jsonb, $6, '', $7, $8, $9, 'ONLAYN', '[]'::jsonb, $10, $11, $12, '[]'::jsonb, '[]'::jsonb, $13, $14, $15, 1, $15, $15)`,
      [
        attId, centerId, stu.owner_uid || '', stu.teacher_uid || '', JSON.stringify(sanitizeJsonList(stu.member_uids)),
        `html_${now}_${attId}`, testTitle, stu.id, stu.group_id || '',
        correct, wrong, pct, theta, se, now
      ]
    );

    const nId = `ntf_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    await pool.query(
      `INSERT INTO notification_records (
        id, center_id, owner_uid, teacher_uid, member_uids, student_id, student_name,
        type, title, message, read, sent_telegram, created_at_epoch, version, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, $5::jsonb, $6, $7, 'TEST', $8, $9, FALSE, FALSE, $10, 1, $10)`,
      [
        nId, centerId, stu.owner_uid || '', stu.teacher_uid || '', JSON.stringify(sanitizeJsonList(stu.member_uids)),
        stu.id, stu.full_name, `🏆 HTML test: ${testTitle}`,
        `👤 ${stu.full_name} — ${correct}/${total} (${pct}%), Rasch Theta: ${theta}`, now
      ]
    );

    const allAtt = (await pool.query('SELECT percentage, test_title, correct_count, wrong_count, rasch_theta FROM test_attempts WHERE center_id = $1 AND student_id = $2 ORDER BY submitted_at_epoch DESC', [centerId, stu.id])).rows;
    const avgPct = allAtt.reduce((s, r) => s + Number(r.percentage || 0), 0) / allAtt.length;
    const recentTestsJson = JSON.stringify(allAtt.slice(0, 12).map((a) => ({
      title: a.test_title,
      mode: 'Onlayn',
      correct: Number(a.correct_count || 0),
      total: Number(a.correct_count || 0) + Number(a.wrong_count || 0),
      pct: Number(a.percentage || 0),
      theta: Number(a.rasch_theta || 0),
      wrong: ''
    })));
    await pool.query(
      `UPDATE parent_portals SET
        average_test_percent = $1, rasch_theta = $2, has_rasch_theta = TRUE, rasch_level_uz = $3,
        recent_tests_json = $4, updated_at_epoch = $5
      WHERE portal_key = $6`,
      [Number(avgPct.toFixed(1)), theta, raschLevelFromTheta(theta), recentTestsJson, now, pk]
    );

    res.json({ ok: true, correctCount: correct, totalCount: total, percentage: pct, raschTheta: theta });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/parent/submit-test', resolveParent, async (req, res) => {
  try {
    await ensureSchema();
    const { portalKey, centerId, studentId } = req.auth;
    const testId = sanitizeShort(req.body?.testId, 64);
    const answers = Array.isArray(req.body?.answers) ? req.body.answers.map((a) => sanitizeShort(a, 160)) : [];

    const test = (await pool.query('SELECT * FROM assessment_tests WHERE id = $1 AND center_id = $2 LIMIT 1', [testId, centerId])).rows[0];
    if (!test) return res.status(404).json({ error: 'Test topilmadi.' });
    const stu = (await pool.query('SELECT * FROM students WHERE id = $1 AND center_id = $2 LIMIT 1', [studentId, centerId])).rows[0];
    if (!stu) return res.status(404).json({ error: "O'quvchi topilmadi." });
    if (!studentCanTakeTest(test, stu)) return res.status(403).json({ error: 'Bu test sizga tayinlanmagan.' });
    if (await activeTestBlock(centerId, studentId, testId)) {
      return res.status(403).json({ error: TEST_BLOCK_MESSAGE, blocked: true });
    }
    // Bir testni bir marta topshirish: javob kaliti oracle orqali ochilmasligi uchun qayta urinish yo'q
    const prevAttempts = (await pool.query(
      'SELECT COUNT(*)::int AS n FROM test_attempts WHERE center_id = $1 AND student_id = $2 AND test_id = $3',
      [centerId, studentId, testId]
    )).rows[0];
    if (prevAttempts && prevAttempts.n > 0) {
      return res.status(403).json({ error: "Bu testni allaqachon topshirgansiz. Qayta topshirish uchun ustoz bilan bog'laning." });
    }

    const nowCheck = nowEpoch();
    const mode = String(test.availability_mode || 'DOIMIY').toUpperCase();
    const wStart = Number(test.window_start_epoch || 0);
    const wEnd = Number(test.window_end_epoch || 0);
    if (mode === 'CHEGARALANGAN' && wEnd > 0) {
      if (wStart > 0 && nowCheck < wStart) {
        return res.status(403).json({ error: "Ushbu test hali boshlanmagan." });
      }
      if (nowCheck > wEnd + 90) {
        return res.status(403).json({ error: "Test topshirish muddati tugagan." });
      }
    }

    const questions = sanitizeJsonList(test.questions_json).sort((a, b) => Number(a.index || 0) - Number(b.index || 0));
    let correct = 0;
    const wrongIndices = [];
    questions.forEach((q, idx) => {
      if (isAnswerCorrectServer(q, answers[idx] || '')) correct++;
      else wrongIndices.push(idx + 1);
    });
    const total = Math.max(1, questions.length);
    const pct = Number(((correct / total) * 100).toFixed(1));
    const { theta, se } = estimateSingleAttemptTheta(correct, total);
    const now = nowEpoch();
    const attId = `at_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;

    await pool.query(
      `INSERT INTO test_attempts (
        id, center_id, owner_uid, teacher_uid, member_uids, attempt_key, test_id, test_title,
        student_id, group_id, mode, answers_json, correct_count, wrong_count, percentage,
        wrong_questions_json, uncertain_questions_json, rasch_theta, rasch_se, submitted_at_epoch,
        version, created_at_epoch, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, $5::jsonb, $6, $7, $8, $9, $10, 'ONLAYN', $11::jsonb, $12, $13, $14, $15::jsonb, '[]'::jsonb, $16, $17, $18, 1, $18, $18)`,
      [
        attId, centerId, stu.owner_uid || '', stu.teacher_uid || '', JSON.stringify(sanitizeJsonList(stu.member_uids)),
        `web_${now}_${attId}`, test.id, test.title, stu.id, stu.group_id || '', JSON.stringify(answers),
        correct, Math.max(0, total - correct), pct, JSON.stringify(wrongIndices), theta, se, now
      ]
    );

    const nId = `ntf_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    await pool.query(
      `INSERT INTO notification_records (
        id, center_id, owner_uid, teacher_uid, member_uids, student_id, student_name,
        type, title, message, read, sent_telegram, created_at_epoch, version, updated_at_epoch
      ) VALUES ($1, $2, $3, $4, $5::jsonb, $6, $7, 'TEST', $8, $9, FALSE, FALSE, $10, 1, $10)`,
      [
        nId, centerId, stu.owner_uid || '', stu.teacher_uid || '', JSON.stringify(sanitizeJsonList(stu.member_uids)),
        stu.id, stu.full_name, `🏆 Veb kabinetdan test: ${test.title}`,
        `👤 ${stu.full_name} — ${correct}/${total} (${pct}%), Rasch Theta: ${theta}`, now
      ]
    );

    // Refresh parent portal summary fields if present
    const allAtt = (await pool.query('SELECT percentage, test_title, correct_count, wrong_count, rasch_theta FROM test_attempts WHERE center_id = $1 AND student_id = $2 ORDER BY submitted_at_epoch DESC', [centerId, studentId])).rows;
    if (allAtt.length > 0) {
      const avgPct = allAtt.reduce((s, r) => s + Number(r.percentage || 0), 0) / allAtt.length;
      const recentTestsJson = JSON.stringify(allAtt.slice(0, 12).map((a) => ({
        title: a.test_title,
        mode: 'Onlayn',
        correct: Number(a.correct_count || 0),
        total: Number(a.correct_count || 0) + Number(a.wrong_count || 0),
        pct: Number(a.percentage || 0),
        theta: Number(a.rasch_theta || 0),
        wrong: ''
      })));
      await pool.query(
        `UPDATE parent_portals SET
          average_test_percent = $1, rasch_theta = $2, has_rasch_theta = TRUE, rasch_level_uz = $3,
          recent_tests_json = $4, updated_at_epoch = $5
        WHERE portal_key = $6`,
        [Number(avgPct.toFixed(1)), theta, raschLevelFromTheta(theta), recentTestsJson, now, portalKey]
      );
    }

    res.json({ ok: true, correctCount: correct, totalCount: total, percentage: pct, raschTheta: theta });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});


// Admin: o'quvchilarni bitta yoki bir nechta ustozga biriktirish (eski o'quvchilar uchun ham).
app.post('/api/center/students/assign-teacher', async (req, res) => {
  const b = req.body || {};
  const centerId = sanitizeShort(b.centerId, 64);
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    const teacherUid = sanitizeShort(b.teacherUid, 120);
    if (!teacherUid) return res.status(400).json({ error: "Ustoz tanlanishi shart." });
    const ids = (Array.isArray(b.studentIds) ? b.studentIds : [])
      .map((x) => sanitizeShort(x, 64))
      .filter(Boolean)
      .slice(0, 500);
    if (!ids.length) return res.status(400).json({ error: "Kamida bitta o'quvchi tanlang." });
    const isAdminUid = teacherUid === center.owner_uid || teacherUid === `admin_${centerId}`;
    if (!isAdminUid) {
      const t = await pool.query('SELECT 1 FROM teachers WHERE center_id = $1 AND teacher_uid = $2 LIMIT 1', [centerId, teacherUid]);
      if (!t.rows.length) return res.status(400).json({ error: "Bunday ustoz bu markazda topilmadi." });
    }
    const members = [...new Set([...(Array.isArray(center.member_uids) ? center.member_uids : []), center.owner_uid, teacherUid].filter(Boolean))].slice(0, 50);
    const r = await pool.query(
      `UPDATE students SET teacher_uid = $1, member_uids = $2::jsonb, manual_teacher = true,
         version = version + 1, updated_at_epoch = $3
       WHERE center_id = $4 AND id = ANY($5::text[]) AND teacher_uid <> $1`,
      [teacherUid, JSON.stringify(members), nowEpoch(), centerId, ids]
    );
    res.json({ ok: true, updated: r.rowCount || 0 });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// ===================== TARIFLAR VA TO'LOV (chek orqali) =====================

// Tarif muddati tugagan markazlarni bepul (FREE) tarifga qaytaradi.
async function sweepExpiredPlans() {
  await ensureSchema();
  const freeRes = await pool.query('SELECT id, name, max_students FROM tariff_plans WHERE is_free = true AND active = true ORDER BY created_at_epoch LIMIT 1');
  const free = freeRes.rows[0];
  if (!free) return 0;
  const now = nowEpoch();
  const r = await pool.query(
    `UPDATE centers SET plan = $1, max_students = $2, plan_id = $3, plan_expires_at_epoch = 0,
       version = version + 1, updated_at_epoch = $4
     WHERE plan_expires_at_epoch > 0 AND plan_expires_at_epoch <= $4`,
    [free.name, Number(free.max_students), free.id, now]
  );
  return r.rowCount || 0;
}

function billingCardView(rows) {
  const map = Object.fromEntries(rows.map((r) => [r.key, r.value]));
  return { number: map.uzum_card_number || '', holder: map.uzum_card_holder || '' };
}

function tariffView(r) {
  return {
    id: r.id,
    name: r.name,
    priceUzs: Number(r.price_uzs),
    maxStudents: Number(r.max_students),
    durationDays: Number(r.duration_days),
    features: r.features || '',
    isFree: !!r.is_free,
    active: !!r.active,
    recommended: !!r.recommended
  };
}

// Markaz admini: tarif, karta ma'lumoti va o'z to'lov so'rovlari
app.get('/api/center/billing', chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    if (req.chatUser.kind !== 'ADMIN') return res.status(403).json({ error: "Faqat markaz admini ko'ra oladi." });
    const centerId = req.chatUser.centerId;
    const [centerRes, tariffRes, settingsRes, reqRes] = await Promise.all([
      pool.query('SELECT plan, max_students, plan_expires_at_epoch, status FROM centers WHERE id = $1', [centerId]),
      pool.query('SELECT * FROM tariff_plans WHERE active = true AND is_free = false ORDER BY price_uzs ASC, created_at_epoch ASC'),
      pool.query("SELECT key, value FROM app_settings WHERE key IN ('uzum_card_number', 'uzum_card_holder')"),
      pool.query(
        'SELECT id, plan_name, amount_uzs, reference, status, created_at_epoch, decided_at_epoch FROM payment_requests WHERE center_id = $1 ORDER BY created_at_epoch DESC LIMIT 20',
        [centerId]
      )
    ]);
    const c = centerRes.rows[0];
    if (!c) return res.status(404).json({ error: 'Markaz topilmadi.' });
    res.json({
      plan: c.plan,
      maxStudents: Number(c.max_students),
      planExpiresAt: Number(c.plan_expires_at_epoch),
      status: c.status,
      tariffs: tariffRes.rows.map(tariffView),
      card: billingCardView(settingsRes.rows),
      requests: reqRes.rows.map((r) => ({
        id: r.id,
        planName: r.plan_name,
        amountUzs: Number(r.amount_uzs),
        reference: r.reference,
        status: r.status,
        createdAt: Number(r.created_at_epoch),
        decidedAt: Number(r.decided_at_epoch)
      })),
      hasPending: reqRes.rows.some((r) => r.status === 'PENDING')
    });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Markaz admini: to'lov cheki bilan so'rov yuborish (bir vaqtda faqat bitta PENDING)
app.post(BILLING_REQUEST_PATH, chatAuth, chatStaffOnly, async (req, res) => {
  try {
    await ensureSchema();
    if (req.chatUser.kind !== 'ADMIN') return res.status(403).json({ error: "Faqat markaz admini to'lov yuborishi mumkin." });
    const centerId = req.chatUser.centerId;
    const planId = sanitizeShort(req.body?.planId, 64);
    const reference = sanitizeShort(req.body?.reference, 120);
    const receipt = String(req.body?.receiptDataUrl || '');
    if (receipt && (receipt.length > RECEIPT_MAX_CHARS || !/^data:image\/(jpeg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(receipt))) {
      return res.status(400).json({ error: "Chek rasmi noto'g'ri yoki juda katta (1 MB gacha)." });
    }
    if (!reference && !receipt) return res.status(400).json({ error: "Chek rasmi yoki tranzaksiya raqamini kiriting." });

    const planRes = await pool.query('SELECT * FROM tariff_plans WHERE id = $1 AND active = true AND is_free = false', [planId]);
    const plan = planRes.rows[0];
    if (!plan) return res.status(400).json({ error: "Tanlangan tarif topilmadi." });

    const pending = await pool.query("SELECT 1 FROM payment_requests WHERE center_id = $1 AND status = 'PENDING' LIMIT 1", [centerId]);
    if (pending.rows.length) return res.status(409).json({ error: "Oldingi to'lov so'rovi hali tekshirilmoqda." });

    const id = `pay_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    await pool.query(
      `INSERT INTO payment_requests (id, center_id, plan_id, plan_name, amount_uzs, reference, receipt_data, status, created_at_epoch)
       VALUES ($1, $2, $3, $4, $5, $6, $7, 'PENDING', $8)`,
      [id, centerId, plan.id, plan.name, Number(plan.price_uzs), reference, receipt, nowEpoch()]
    );
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super admin: tarif, karta va to'lov so'rovlari ro'yxati
app.get('/api/super-admin/billing', requireRole('SUPER_ADMIN'), async (_req, res) => {
  try {
    await ensureSchema();
    const [tariffRes, settingsRes, reqRes] = await Promise.all([
      pool.query('SELECT * FROM tariff_plans ORDER BY is_free DESC, active DESC, price_uzs ASC, created_at_epoch ASC'),
      pool.query("SELECT key, value FROM app_settings WHERE key IN ('uzum_card_number', 'uzum_card_holder')"),
      pool.query(
        `SELECT p.id, p.center_id, c.name AS center_name, p.plan_name, p.amount_uzs, p.reference, p.status,
                p.created_at_epoch, p.decided_at_epoch, (p.receipt_data <> '') AS has_receipt
         FROM payment_requests p LEFT JOIN centers c ON c.id = p.center_id
         ORDER BY (p.status = 'PENDING') DESC, p.created_at_epoch DESC LIMIT 100`
      )
    ]);
    res.json({
      tariffs: tariffRes.rows.map(tariffView),
      card: billingCardView(settingsRes.rows),
      requests: reqRes.rows.map((r) => ({
        id: r.id,
        centerId: r.center_id,
        centerName: r.center_name || r.center_id,
        planName: r.plan_name,
        amountUzs: Number(r.amount_uzs),
        reference: r.reference,
        status: r.status,
        hasReceipt: !!r.has_receipt,
        createdAt: Number(r.created_at_epoch),
        decidedAt: Number(r.decided_at_epoch)
      }))
    });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super admin: chekni ko'rish uchun (rasm faqat so'ralganda yuboriladi)
app.get('/api/super-admin/billing/requests/:id/receipt', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const r = await pool.query('SELECT receipt_data FROM payment_requests WHERE id = $1', [sanitizeShort(req.params.id, 64)]);
    res.json({ receiptDataUrl: r.rows[0]?.receipt_data || '' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super admin: tarifni qo'shish yoki tahrirlash
app.post('/api/super-admin/tariffs', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const id = sanitizeShort(req.body?.id, 64) || `tariff_${crypto.randomUUID().replace(/-/g, '').slice(0, 12)}`;
    const name = sanitizeShort(req.body?.name, 40).toUpperCase();
    const isFree = req.body?.isFree === true;
    const active = req.body?.active !== false;
    const recommended = req.body?.recommended === true;
    const priceUzs = Math.min(1_000_000_000_000, Math.max(0, Math.floor(Number(req.body?.priceUzs || 0))));
    const maxStudents = Math.min(100000, Math.max(1, Math.floor(Number(req.body?.maxStudents || 30))));
    const durationDays = Math.min(3650, Math.max(0, Math.floor(Number(req.body?.durationDays || 0))));
    const features = sanitizeShort(req.body?.features, 2000);
    if (!name) return res.status(400).json({ error: "Tarif nomi kiritilishi shart." });
    if (!isFree && durationDays < 1) return res.status(400).json({ error: "Pulli tarif uchun muddat (kun) kiritilishi shart." });
    const now = nowEpoch();
    if (isFree) await pool.query('UPDATE tariff_plans SET is_free = false WHERE id <> $1', [id]);
    if (recommended && !isFree) await pool.query('UPDATE tariff_plans SET recommended = false WHERE id <> $1', [id]);
    await pool.query(
      `INSERT INTO tariff_plans (id, name, price_uzs, max_students, duration_days, features, is_free, active, created_at_epoch, updated_at_epoch, recommended)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $9, $10)
       ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, price_uzs = EXCLUDED.price_uzs,
         max_students = EXCLUDED.max_students, duration_days = EXCLUDED.duration_days,
         features = EXCLUDED.features, is_free = EXCLUDED.is_free, active = EXCLUDED.active,
         updated_at_epoch = EXCLUDED.updated_at_epoch, recommended = EXCLUDED.recommended`,
      [id, name, priceUzs, maxStudents, isFree ? 0 : durationDays, features, isFree, isFree ? true : active, now, recommended && !isFree]
    );
    res.json({ ok: true, id });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super admin: tarifni o'chirish (faqat yashirish; bepul tarif o'chirilmaydi)
// Markazni to'liq o'chirish: barcha bog'liq ma'lumotlar bilan birga. Tasdiq uchun markaz nomi yuboriladi.
const CENTER_SCOPED_TABLES = [
  'chat_thread_blocks', 'test_blocks', 'test_pdfs', 'journal_unlocks', 'journal_unlock_requests',
  'journal_unlock_log', 'payment_requests', 'admin_portals', 'attendance_records', 'homework_records',
  'assessment_tests', 'test_attempts', 'payment_records', 'chat_messages', 'notification_records',
  'parent_portals', 'students', 'study_groups', 'teachers'
];

// Super Admin: markazni avto tozalashdan himoyalash (yoki himoyani olib tashlash).
app.post('/api/super-admin/centers/:id/keep-forever', requireRole('SUPER_ADMIN'), async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  try {
    await ensureSchema();
    const keep = req.body?.keep === true;
    const r = await pool.query('UPDATE centers SET keep_forever = $2 WHERE id = $1 RETURNING id, keep_forever', [req.params.id, keep]);
    if (!r.rows[0]) return res.status(404).json({ error: 'Markaz topilmadi.' });
    responseCache.clear();
    res.json({ ok: true, centerId: r.rows[0].id, keepForever: r.rows[0].keep_forever });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.delete('/api/super-admin/centers/:id', requireRole('SUPER_ADMIN'), async (req, res) => {
  const centerId = sanitizeShort(req.params.id, 80);
  let client;
  try {
    await ensureSchema();
    const found = (await pool.query('SELECT name FROM centers WHERE id = $1', [centerId])).rows[0];
    if (!found) return res.status(404).json({ error: 'Markaz topilmadi.' });
    const typed = String(req.body?.confirmName || '').trim();
    if (typed !== String(found.name || '').trim()) {
      return res.status(400).json({ error: "Tasdiq noto'g'ri: markaz nomini aniq kiriting." });
    }
    client = await pool.connect();
    await client.query('BEGIN');
    for (const table of CENTER_SCOPED_TABLES) {
      await client.query(`DELETE FROM ${table} WHERE center_id = $1`, [centerId]);
    }
    await client.query('DELETE FROM centers WHERE id = $1', [centerId]);
    await client.query('COMMIT');
    responseCache.clear();
    return res.json({ ok: true, deletedCenterId: centerId, name: found.name });
  } catch (err) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    console.error('Markazni o\'chirishda xato:', err.message);
    return res.status(500).json({ error: "Markazni o'chirib bo'lmadi." });
  } finally {
    if (client) client.release();
  }
});

// Bepul markazni butunlay o'chirish (tranzaksiya bilan). Qaytarib bo'lmaydi.
async function deleteCenterCascade(centerId) {
  const client = await pool.connect();
  try {
    await client.query('BEGIN');
    for (const table of CENTER_SCOPED_TABLES) {
      await client.query(`DELETE FROM ${table} WHERE center_id = $1`, [centerId]);
    }
    await client.query('DELETE FROM centers WHERE id = $1', [centerId]);
    await client.query('COMMIT');
  } catch (err) {
    await client.query('ROLLBACK').catch(() => {});
    throw err;
  } finally {
    client.release();
  }
  responseCache.clear();
}

// Bepul tarifdagi markazlar: 7 kundan beri faol bo'lmasa (yoki o'quvchisi bo'lmasa) avtomatik o'chiriladi.
const FREE_INACTIVE_DAYS = 7;
async function sweepInactiveFreeCenters() {
  await ensureSchema();
  // created_at_epoch / updated_at_epoch sekundda saqlanadi: cutoff ham sekundda bo'lishi shart
  const cutoff = Math.floor(Date.now() / 1000) - FREE_INACTIVE_DAYS * 24 * 60 * 60;
  const rows = (await pool.query(
    `SELECT c.id, c.name FROM centers c
     WHERE c.plan_id IN (SELECT id FROM tariff_plans WHERE is_free = true)
       AND c.keep_forever = FALSE
       AND c.created_at_epoch < $1
       AND (
         c.updated_at_epoch < $1
         OR NOT EXISTS (SELECT 1 FROM students s WHERE s.center_id = c.id)
       )
     LIMIT 50`,
    [cutoff]
  )).rows;
  for (const row of rows) {
    await deleteCenterCascade(row.id);
    console.log(`Faol bo'lmagan bepul markaz o'chirildi: ${row.name} (${row.id})`);
  }
  return rows.length;
}

app.delete('/api/super-admin/tariffs/:id', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const r = await pool.query('UPDATE tariff_plans SET active = false, updated_at_epoch = $2 WHERE id = $1 AND is_free = false', [sanitizeShort(req.params.id, 64), nowEpoch()]);
    if (!r.rowCount) return res.status(400).json({ error: "Bepul tarifni o'chirib bo'lmaydi yoki tarif topilmadi." });
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super admin: Uzum karta ma'lumotini saqlash
app.put('/api/super-admin/payment-settings', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const number = String(req.body?.cardNumber || '').replace(/\s+/g, '');
    const holder = sanitizeShort(req.body?.cardHolder, 80);
    if (!/^\d{16}$/.test(number)) return res.status(400).json({ error: "Karta raqami 16 ta raqamdan iborat bo'lishi kerak." });
    const now = nowEpoch();
    await pool.query(
      `INSERT INTO app_settings (key, value, updated_at_epoch) VALUES ('uzum_card_number', $1, $3), ('uzum_card_holder', $2, $3)
       ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [number, holder, now]
    );
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Super admin: to'lovni tasdiqlash (tarif muddati boshlanadi) yoki rad etish
app.post('/api/super-admin/payment-requests/:id/decide', requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    await ensureSchema();
    const id = sanitizeShort(req.params.id, 64);
    const approve = req.body?.approve === true;
    const reqRes = await pool.query("SELECT * FROM payment_requests WHERE id = $1 AND status = 'PENDING'", [id]);
    const pr = reqRes.rows[0];
    if (!pr) return res.status(400).json({ error: "So'rov topilmadi yoki allaqachon ko'rib chiqilgan." });
    const now = nowEpoch();
    if (!approve) {
      await pool.query("UPDATE payment_requests SET status = 'REJECTED', decided_at_epoch = $2 WHERE id = $1", [id, now]);
      return res.json({ ok: true, status: 'REJECTED' });
    }
    const planRes = await pool.query('SELECT * FROM tariff_plans WHERE id = $1', [pr.plan_id]);
    const plan = planRes.rows[0];
    if (!plan) return res.status(400).json({ error: "Tarif topilmadi." });
    const expiresAt = Number(plan.duration_days) > 0 ? now + Number(plan.duration_days) * 86400 : 0;
    await pool.query(
      `UPDATE centers SET plan = $2, max_students = $3, plan_id = $4, plan_expires_at_epoch = $5,
         version = version + 1, updated_at_epoch = $6 WHERE id = $1`,
      [pr.center_id, plan.name, Number(plan.max_students), plan.id, expiresAt, now]
    );
    await pool.query("UPDATE payment_requests SET status = 'APPROVED', decided_at_epoch = $2 WHERE id = $1", [id, now]);
    sendPushToCenter(pr.center_id, { title: 'Tarif faollashtirildi', body: `${plan.name} tarifi faollashtirildi`, kind: 'ADMIN' })
      .catch((e) => console.error('[push] tarif:', e.message));
    res.json({ ok: true, status: 'APPROVED', expiresAt });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.get('*', (_req, res) => {
  res.sendFile(path.join(__dirname, 'public', 'index.html'));
});


// ---------- Kunlik eslatmalar (18:00) va admin xulosasi (21:00), Toshkent vaqti ----------
const PUSH_TZ = 'Asia/Tashkent';
function tashkentNow(date = new Date()) {
  const p = Object.fromEntries(
    new Intl.DateTimeFormat('en-CA', { timeZone: PUSH_TZ, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', hour12: false })
      .formatToParts(date).map((x) => [x.type, x.value])
  );
  return { day: `${p.year}-${p.month}-${p.day}`, monthKey: `${p.year}-${p.month}`, hour: Number(p.hour) % 24, dayOfMonth: Number(p.day) };
}

// Bir marta yuborilganini eslab qoladi (server qayta ishga tushsa ham takror yubormaslik uchun).
async function claimPushLog(key) {
  const r = await pool.query(
    'INSERT INTO push_reminder_log (key, sent_at_epoch) VALUES ($1, $2) ON CONFLICT (key) DO NOTHING RETURNING key',
    [key, Date.now()]
  );
  return r.rowCount > 0;
}

async function sendAbsenceAndDebtReminders(centerId, now) {
  const absent = (await pool.query(
    `SELECT a.student_id, s.full_name FROM attendance_records a
       JOIN students s ON s.id = a.student_id AND s.center_id = a.center_id
      WHERE a.center_id = $1 AND a.date = $2 AND a.status = 'KELMADI'`,
    [centerId, now.day]
  )).rows;
  for (const row of absent) {
    if (!(await claimPushLog(`absent|${centerId}|${now.day}|${row.student_id}`))) continue;
    pushToStudentParents(centerId, [row.student_id], 'Darsga kelmadi',
      `${row.full_name} bugun darsga kelmadi.`, 'absent');
  }
  // Qarzdorlik: joriy oyning oxirgi to'lov yozuvi bo'yicha. Eslatma haftada bir marta.
  const weekBucket = Math.floor((now.dayOfMonth - 1) / 7);
  const debtors = (await pool.query(
    `SELECT DISTINCT ON (student_id) student_id, student_name, debt_amount FROM payment_records
      WHERE center_id = $1 AND month_key = $2 ORDER BY student_id, created_at_epoch DESC`,
    [centerId, now.monthKey]
  )).rows.filter((r) => Number(r.debt_amount) > 0);
  for (const d of debtors) {
    if (!(await claimPushLog(`debt|${centerId}|${now.monthKey}|${d.student_id}|${weekBucket}`))) continue;
    pushToStudentParents(centerId, [d.student_id], "To'lov eslatmasi",
      `${d.student_name}: ${Number(d.debt_amount).toLocaleString('en-US')} so'm qarz bor. Iltimos, to'lovni amalga oshiring.`, 'debt');
  }
}

async function sendDailyAdminSummary(centerId, now) {
  if (!(await claimPushLog(`summary|${centerId}|${now.day}`))) return;
  const att = (await pool.query(
    'SELECT status, COUNT(*)::int AS n FROM attendance_records WHERE center_id = $1 AND date = $2 GROUP BY status',
    [centerId, now.day]
  )).rows;
  const count = (st) => att.find((r) => r.status === st)?.n || 0;
  const present = count('KELDI') + count('KECHIKDI');
  const absent = count('KELMADI');
  const pays = (await pool.query(
    'SELECT COALESCE(SUM(paid_amount), 0) AS total, COUNT(*)::int AS n FROM payment_records WHERE center_id = $1 AND payment_date = $2',
    [centerId, now.day]
  )).rows[0];
  await sendPushToCenter(centerId, {
    title: 'Kunlik xulosa',
    body: `Davomat: ${present} ta keldi, ${absent} ta kelmadi. To'lovlar: ${Number(pays.total).toLocaleString('en-US')} so'm (${pays.n} ta).`,
    kind: 'ADMIN',
  });
}

// To'lov muddatidan 3 kun oldin, hali to'liq to'lamagan o'quvchilar ota-onasiga eslatma.
async function sendPaymentDueReminders(centerId, now) {
  const center = (await pool.query('SELECT payment_due_day FROM centers WHERE id = $1', [centerId])).rows[0];
  const due = Number(center?.payment_due_day || 0);
  if (!due || now.dayOfMonth !== due - 3) return;
  const students = (await pool.query(
    `SELECT s.id, s.full_name FROM students s
      WHERE s.center_id = $1
        AND NOT EXISTS (SELECT 1 FROM payment_records p
                         WHERE p.center_id = s.center_id AND p.student_id = s.id
                           AND p.month_key = $2 AND p.debt_amount <= 0)`,
    [centerId, now.monthKey]
  )).rows;
  for (const st of students) {
    if (!(await claimPushLog(`due|${centerId}|${now.monthKey}|${st.id}`))) continue;
    pushToStudentParents(centerId, [st.id], "To'lov muddati yaqinlashmoqda",
      `${st.full_name}: to'lov muddati ${due}-sana. Iltimos, oldindan to'lang.`, 'due');
  }
}

// Navbatda turgan (kechasi kelgan) xabarlarni ertalab yuboradi.
async function flushPendingPushes() {
  const rows = (await pool.query(
    'DELETE FROM pending_pushes RETURNING center_id, student_ids, title, body, kind'
  )).rows;
  for (const r of rows) {
    sendParentPush(r.center_id, String(r.student_ids).split(',').filter(Boolean), r.title, r.body, r.kind);
  }
}

async function runDailyPushJobs() {
  if (!pool || !loadFcmServiceAccount()) return;
  await ensureSchema();
  const now = tashkentNow();
  if (now.hour === 8) {
    await flushPendingPushes().catch((e) => console.error('[push] navbat:', e.message));
    return;
  }
  if (now.hour !== 18 && now.hour !== 21) return;
  const centers = (await pool.query('SELECT DISTINCT center_id FROM push_tokens')).rows.map((r) => r.center_id);
  for (const centerId of centers) {
    try {
      if (now.hour === 18) {
        await sendAbsenceAndDebtReminders(centerId, now);
        await sendPaymentDueReminders(centerId, now);
      } else {
        await sendDailyAdminSummary(centerId, now);
      }
    } catch (e) {
      console.error('[push] kunlik ish xatosi:', centerId, e.message);
    }
  }
}

// Admin: oylik to'lov kunini belgilaydi (4..28). Shu kunga 3 kun qolganda eslatma yuboriladi.
app.post('/api/center/payment-due-day', async (req, res) => {
  if (!pool) return res.status(503).json({ error: 'Neon ulanmagan.' });
  const centerId = String(req.body?.centerId || '').trim();
  const day = Number(req.body?.day);
  try {
    await ensureSchema();
    const center = await requireAdminCenter(req, centerId);
    if (!center) return res.status(401).json({ error: "Kirish ruxsati yo'q." });
    if (!Number.isInteger(day) || day < 4 || day > 28) {
      return res.status(400).json({ error: "To'lov kuni 4 va 28 oralig'ida bo'lishi kerak." });
    }
    await pool.query('UPDATE centers SET payment_due_day = $1 WHERE id = $2', [day, centerId]);
    res.json({ ok: true, day });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Ota-ona: qaysi turdagi bildirishnomalar o'chirilgan (GET) va o'zgartirish (POST).
const PARENT_PUSH_KINDS = ['score', 'payment', 'absent', 'debt', 'due'];
app.get('/api/push/preferences', chatAuth, async (req, res) => {
  try {
    await ensureSchema();
    const u = req.chatUser;
    if (u.kind !== 'PARENT') return res.json({ disabled: [] });
    const rows = (await pool.query(
      'SELECT kind FROM parent_push_optout WHERE center_id = $1 AND student_id = $2', [u.centerId, u.id]
    )).rows;
    res.json({ disabled: rows.map((r) => r.kind) });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/push/preferences', chatAuth, async (req, res) => {
  try {
    await ensureSchema();
    const u = req.chatUser;
    if (u.kind !== 'PARENT') return res.status(403).json({ error: "Faqat ota-onalar uchun." });
    const kind = String(req.body?.kind || '').toLowerCase();
    if (!PARENT_PUSH_KINDS.includes(kind)) return res.status(400).json({ error: "Noto'g'ri bildirishnoma turi." });
    if (req.body?.enabled === false) {
      await pool.query(
        'INSERT INTO parent_push_optout (center_id, student_id, kind) VALUES ($1,$2,$3) ON CONFLICT DO NOTHING',
        [u.centerId, u.id, kind]
      );
    } else {
      await pool.query(
        'DELETE FROM parent_push_optout WHERE center_id = $1 AND student_id = $2 AND kind = $3',
        [u.centerId, u.id, kind]
      );
    }
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

app.listen(PORT, () => {
  console.log(`Ta'lim Nazorati Render Web Portal listening on port ${PORT}`);
  ensureSchema().catch((e) => console.error('Sxema yuklanmadi:', e.message));
  sweepExpiredPlans().catch((e) => console.error('Tarif muddatini tekshirishda xato:', e.message));
  setInterval(() => {
    sweepExpiredPlans().catch((e) => console.error('Tarif muddatini tekshirishda xato:', e.message));
  }, 10 * 60 * 1000);
  sweepInactiveFreeCenters().catch((e) => console.error('Bepul markazlarni tozalashda xato:', e.message));
  setInterval(() => {
    sweepInactiveFreeCenters().catch((e) => console.error('Bepul markazlarni tozalashda xato:', e.message));
  }, 60 * 60 * 1000);
  setInterval(() => {
    runDailyPushJobs().catch((e) => console.error('[push] kunlik ish:', e.message));
  }, 10 * 60 * 1000);
});
