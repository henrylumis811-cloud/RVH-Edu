import { buildApp } from './app.js';
import { env } from './config/env.js';
import { pool } from './db/pool.js';
import { runLearningAssetCleanupBatch } from './services/learning-asset-cleanup.js';

const app = await buildApp();

try {
  await app.listen({ host: env.HOST, port: env.PORT });
} catch (error) {
  app.log.error({ err: error }, 'Unable to start RVH Edu Central');
  await pool.end();
  process.exit(1);
}

const cleanupTimer = setInterval(() => {
  void runLearningAssetCleanupBatch().catch(error => app.log.error({ err: error }, 'Learning attachment cleanup batch failed'));
}, 60_000);
cleanupTimer.unref();
void runLearningAssetCleanupBatch().catch(error => app.log.error({ err: error }, 'Initial learning attachment cleanup batch failed'));

const shutdown = async (signal: string): Promise<void> => {
  clearInterval(cleanupTimer);
  app.log.info({ signal }, 'Shutting down gracefully');
  await app.close();
  await pool.end();
  process.exit(0);
};

process.on('SIGINT', () => void shutdown('SIGINT'));
process.on('SIGTERM', () => void shutdown('SIGTERM'));
