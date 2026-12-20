#!/usr/bin/env node
// HTML test javoblar kalitini Neon bazasiga yozadi (bir marta, yoki kalit o'zgarganda).
// Ishlatish:
//   NEON_DATABASE_URL=... node scripts/seed-html-test-keys.js <test.json> "<Test nomi>"
// test.json: [{ "n":1, "q":"...", "options":[...], "answer":0 }, ...]  (answer = 0-based to'g'ri javob indeksi)
// Kalit repoga yozilmaydi; faqat bazaga yoziladi.
const fs = require('fs');
const { Pool } = require('pg');

async function main() {
  const [, , file, title] = process.argv;
  if (!file || !title) {
    console.error('Ishlatish: node scripts/seed-html-test-keys.js <test.json> "<Test nomi>"');
    process.exit(1);
  }
  const raw = JSON.parse(fs.readFileSync(file, 'utf8'));
  if (!Array.isArray(raw) || raw.length === 0) throw new Error('JSON ro\'yxati bo\'sh yoki noto\'g\'ri.');
  const answers = raw.map((q, i) => {
    const a = Number(q.answer);
    if (!Number.isInteger(a) || a < 0 || a >= (q.options || []).length) {
      throw new Error(`Savol ${i + 1}: javob indeksi noto'g'ri.`);
    }
    return a;
  });

  const dbUrl = process.env.NEON_DATABASE_URL || process.env.DATABASE_URL;
  if (!dbUrl) throw new Error('NEON_DATABASE_URL o\'rnatilmagan.');
  const pool = new Pool({ connectionString: dbUrl, ssl: { rejectUnauthorized: true } });
  try {
    await pool.query(`CREATE TABLE IF NOT EXISTS html_test_keys (
      test_title TEXT PRIMARY KEY,
      answers_json JSONB NOT NULL,
      updated_at_epoch BIGINT NOT NULL DEFAULT 0
    )`);
    await pool.query(
      `INSERT INTO html_test_keys (test_title, answers_json, updated_at_epoch)
       VALUES ($1, $2::jsonb, $3)
       ON CONFLICT (test_title) DO UPDATE SET answers_json = EXCLUDED.answers_json, updated_at_epoch = EXCLUDED.updated_at_epoch`,
      [title, JSON.stringify(answers), Math.floor(Date.now() / 1000)]
    );
    console.log(`Kalit saqlandi: "${title}" (${answers.length} ta savol).`);
  } finally {
    await pool.end();
  }
}

main().catch((e) => {
  console.error(e.message || e);
  process.exit(1);
});
