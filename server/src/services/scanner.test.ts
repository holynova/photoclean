import test from 'node:test';
import assert from 'node:assert/strict';
import os from 'node:os';
import path from 'node:path';
import fs from 'node:fs/promises';

test('hammingDistanceHex64 computes bit distance accurately', async () => {
  const { hammingDistanceHex64 } = await import('./scanner.js');
  assert.equal(hammingDistanceHex64('0000000000000000', '0000000000000000'), 0);
  assert.equal(hammingDistanceHex64('0000000000000000', '000000000000000f'), 4);
  assert.equal(hammingDistanceHex64('ffffffffffffffff', '0000000000000000'), 64);
});

test('demo library generation + scanner clusters burst shots and picks sharpest as best', async () => {
  const tmpDataDir = await fs.mkdtemp(path.join(os.tmpdir(), 'photoclean-test-'));
  process.env.PHOTOCLEAN_DATA_DIR = tmpDataDir;

  const { generateDemoLibrary } = await import('./demoGen.js');
  const { analyzeImageMetrics, scanFolder } = await import('./scanner.js');
  const { getDb, closeDb } = await import('../db/database.js');
  const { trashPhotos, restoreQuarantinedPhoto } = await import('./trasher.js');

  try {
    const demo = await generateDemoLibrary();
    assert.ok(demo.generatedCount >= 20);

    const db = getDb();
    const res = db
      .prepare('INSERT OR REPLACE INTO folders (path, name, added_at) VALUES (?, ?, ?)')
      .run(demo.dir, 'Test Demo', Date.now());
    const folderId = Number(res.lastInsertRowid);

    const progress = await scanFolder(folderId);
    assert.equal(progress.phase, 'done');
    assert.ok(progress.processedFiles >= demo.generatedCount);

    const sunsetShots = db
      .prepare(
        `SELECT id, filename, sharpness, quality_score, stack_id
         FROM photos
         WHERE filename LIKE 'IMG_400%_sunset%'
         ORDER BY quality_score DESC`
      )
      .all() as Array<{
      id: number;
      filename: string;
      sharpness: number;
      quality_score: number;
      stack_id: string | null;
    }>;

    assert.equal(sunsetShots.length, 3);
    assert.ok(sunsetShots[0].stack_id, 'Sunset burst should be clustered into a stack');
    assert.equal(sunsetShots[0].stack_id, sunsetShots[1].stack_id);
    assert.equal(sunsetShots[0].stack_id, sunsetShots[2].stack_id);
    assert.equal(
      sunsetShots[0].filename,
      'IMG_4001_sunset_burst_sharp.jpg',
      'Sharpest photo should be ranked #1'
    );

    const screenshots = db
      .prepare(`SELECT COUNT(*) as c FROM photos WHERE is_screenshot = 1`)
      .get() as { c: number };
    assert.ok(screenshots.c >= 4, 'Should detect generated screenshots');

    const targetId = sunsetShots[2].id;
    const trashRes = await trashPhotos([targetId], 'quarantine');
    assert.deepEqual(trashRes.deletedIds, [targetId]);
    assert.ok(trashRes.freedBytes > 0);

    const restored = await restoreQuarantinedPhoto(targetId);
    assert.equal(restored, true);
    const activeAgain = db
      .prepare(`SELECT status FROM photos WHERE id = ?`)
      .get(targetId) as { status: string };
    assert.equal(activeAgain.status, 'active');

    const metrics = await analyzeImageMetrics(path.join(demo.dir, 'IMG_4001_sunset_burst_sharp.jpg'));
    assert.equal(metrics.dhash.length, 16);
    assert.ok(metrics.sharpness > 0);
  } finally {
    closeDb();
    await fs.rm(tmpDataDir, { recursive: true, force: true });
  }
});
