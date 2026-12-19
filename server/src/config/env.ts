import 'dotenv/config';
import { z } from 'zod';

const envSchema = z.object({
  NODE_ENV: z.enum(['development', 'test', 'production']).default('development'),
  HOST: z.string().default('127.0.0.1'),
  PORT: z.coerce.number().int().min(1).max(65535).default(8080),
  LOG_LEVEL: z.enum(['fatal', 'error', 'warn', 'info', 'debug', 'trace', 'silent']).default('info'),
  DATABASE_URL: z.string().min(1),
  CORS_ORIGINS: z.string().default(''),
  RATE_LIMIT_MAX: z.coerce.number().int().positive().default(100),
  RATE_LIMIT_WINDOW: z.string().default('1 minute'),
  ROOT_BOOTSTRAP_SECRET: z.string().min(32).optional(),
  SESSION_TTL_HOURS: z.coerce.number().int().min(1).max(168).default(12),
  RESEND_API_KEY: z.preprocess(value => value === '' ? undefined : value, z.string().min(10).optional()),
  EMAIL_FROM: z.preprocess(value => value === '' ? undefined : value, z.string().email().optional()),
  RESOURCE_STORAGE_DIR: z.string().min(1).default('./var/resource-assets'),
  EMAIL_BRAND_NAME: z.string().min(1).max(80).refine(value => !/[\r\n<>]/.test(value), 'must not contain header or markup characters').default('RVH Edu')
});

const parsed = envSchema.safeParse(process.env);
if (!parsed.success) {
  // Do not print environment values; they may contain credentials.
  console.error('Invalid server environment configuration:', parsed.error.issues.map(i => `${i.path.join('.')}: ${i.message}`));
  process.exit(1);
}

if (Boolean(parsed.data.RESEND_API_KEY) !== Boolean(parsed.data.EMAIL_FROM)) {
  console.error('Invalid server environment configuration: RESEND_API_KEY and EMAIL_FROM must be configured together.');
  process.exit(1);
}

export const env = {
  ...parsed.data,
  corsOrigins: parsed.data.CORS_ORIGINS.split(',').map(v => v.trim()).filter(Boolean)
};
