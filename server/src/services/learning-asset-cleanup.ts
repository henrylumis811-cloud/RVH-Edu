import { rm } from 'node:fs/promises';
import { resolve } from 'node:path';
import { env } from '../config/env.js';
import { pool } from '../db/pool.js';

/** Process a small leased batch. Failed deletes remain durable and retry with backoff. */
export async function runLearningAssetCleanupBatch(limit = 10): Promise<number> {
  const safeLimit = Math.max(1, Math.min(25, Math.trunc(limit)));
  const claim = await pool.query(
    `WITH due AS (
       SELECT id FROM learning_resource_asset_cleanup_jobs
        WHERE next_attempt_at <= now() AND (locked_until IS NULL OR locked_until < now())
        ORDER BY next_attempt_at, id LIMIT $1 FOR UPDATE SKIP LOCKED
     )
     UPDATE learning_resource_asset_cleanup_jobs j
        SET locked_until=now() + interval '5 minutes', attempts=attempts+1
       FROM due WHERE j.id=due.id
     RETURNING j.id,j.storage_key,j.attempts`, [safeLimit]
  );
  let completed = 0;
  for (const job of claim.rows as Array<{id:number;storage_key:string;attempts:number}>) {
    try {
      await rm(resolve(env.RESOURCE_STORAGE_DIR, job.storage_key), { force: true });
      await pool.query('DELETE FROM learning_resource_asset_cleanup_jobs WHERE id=$1', [job.id]);
      completed += 1;
    } catch (error) {
      const message = error instanceof Error ? error.message.slice(0, 500) : 'unknown filesystem error';
      const delaySeconds = Math.min(86400, 30 * (2 ** Math.min(job.attempts - 1, 10)));
      await pool.query(
        `UPDATE learning_resource_asset_cleanup_jobs
            SET locked_until=NULL, next_attempt_at=now() + ($2::int * interval '1 second'), last_error=$3
          WHERE id=$1`, [job.id, delaySeconds, message]
      );
    }
  }
  return completed;
}
