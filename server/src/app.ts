import Fastify, { type FastifyInstance } from 'fastify';
import cors from '@fastify/cors';
import helmet from '@fastify/helmet';
import rateLimit from '@fastify/rate-limit';
import { env } from './config/env.js';
import { registerHealthRoutes } from './routes/health.js';
import { registerAuthRoutes } from './routes/auth.js';
import { registerPlatformAdminRoutes } from './routes/platform-admin.js';
import { registerPlatformOverviewRoutes } from './routes/platform-overview.js';
import { registerSchoolRoutes } from './routes/schools.js';
import { registerSchoolMemberRoutes } from './routes/school-members.js';
import { registerSchoolInvitationRoutes } from './routes/school-invitations.js';
import { registerAcademicRoutes, registerAcademicAssessmentRoutes, registerAcademicEnrollmentRoutes, registerAcademicGradingRoutes } from './routes/academic.js';
import { registerLearningResourceRoutes } from './routes/learning-resources.js';

export async function buildApp(): Promise<FastifyInstance> {
  const app = Fastify({
    logger: {
      level: env.LOG_LEVEL,
      redact: {
        paths: ['req.headers.authorization', 'req.headers.cookie', 'password', 'token', 'refreshToken'],
        censor: '[REDACTED]'
      }
    },
    trustProxy: false,
    bodyLimit: 1_048_576,
    requestTimeout: 15_000,
    genReqId: () => crypto.randomUUID()
  });

  await app.register(helmet, { global: true });
  await app.register(cors, {
    origin: env.corsOrigins.length ? env.corsOrigins : false,
    credentials: false
  });
  // Resource binaries are accepted only through bounded, authenticated routes.
  app.addContentTypeParser(['application/pdf', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', 'image/jpeg', 'image/png'], { parseAs: 'buffer', bodyLimit: 12 * 1024 * 1024 }, (_request, body, done) => done(null, body));

  await app.register(rateLimit, {
    global: true,
    max: env.RATE_LIMIT_MAX,
    timeWindow: env.RATE_LIMIT_WINDOW
  });

  app.get('/api/v1', async () => ({
    name: 'RVH Edu Central API',
    version: 'v1',
    status: 'foundation'
  }));
  await registerHealthRoutes(app);
  await registerAuthRoutes(app);
  await registerPlatformAdminRoutes(app);
  await registerPlatformOverviewRoutes(app);
  await registerSchoolRoutes(app);
  await registerSchoolMemberRoutes(app);
  await registerSchoolInvitationRoutes(app);
  await registerAcademicRoutes(app);
  await registerAcademicAssessmentRoutes(app);
  await registerAcademicEnrollmentRoutes(app);
  await registerAcademicGradingRoutes(app);
  await registerLearningResourceRoutes(app);

  app.setNotFoundHandler((_request, reply) => {
    return reply.code(404).send({ error: 'not_found', message: 'The requested resource was not found.' });
  });
  app.setErrorHandler((error: unknown, request, reply) => {
    request.log.error({ err: error }, 'Request failed');
    const candidateStatus = typeof error === 'object' && error !== null && 'statusCode' in error
      ? error.statusCode : undefined;
    const status = typeof candidateStatus === 'number' && candidateStatus >= 400 && candidateStatus < 600
      ? candidateStatus : 500;
    const message = error instanceof Error ? error.message : 'An unexpected server error occurred.';
    return reply.code(status).send({
      error: status >= 500 ? 'internal_error' : 'request_error',
      message: status >= 500 ? 'An unexpected server error occurred.' : message,
      requestId: request.id
    });
  });

  return app;
}
