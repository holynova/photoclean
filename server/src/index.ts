import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import Fastify from 'fastify';
import cors from '@fastify/cors';
import fastifyStatic from '@fastify/static';
import open from 'open';
import { HOST, PORT, WEB_DIST_DIR, ensureDataDirs } from './config.js';
import { getDb, closeDb } from './db/database.js';
import { folderRoutes } from './routes/folders.js';
import { bookRoutes } from './routes/books.js';
import { photoRoutes } from './routes/photos.js';
import { statsRoutes } from './routes/stats.js';

export async function createApp() {
  ensureDataDirs();
  getDb();

  const app = Fastify({
    logger: false,
  });

  await app.register(cors, {
    origin: true,
  });

  app.get('/api/health', async () => ({
    ok: true,
    name: 'PhotoClean',
    platform: process.platform,
    nodeVersion: process.version,
  }));

  await app.register(folderRoutes);
  await app.register(bookRoutes);
  await app.register(photoRoutes);
  await app.register(statsRoutes);

  // Serve built frontend if web/dist exists
  if (fs.existsSync(WEB_DIST_DIR)) {
    await app.register(fastifyStatic, {
      root: WEB_DIST_DIR,
      prefix: '/',
    });

    app.setNotFoundHandler((req, reply) => {
      if (req.url.startsWith('/api/')) {
        return reply.code(404).send({ error: 'API endpoint not found' });
      }
      return reply.sendFile('index.html');
    });
  }

  return app;
}

async function main() {
  const app = await createApp();

  const shutdown = async () => {
    await app.close();
    closeDb();
    process.exit(0);
  };
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);

  const address = await app.listen({ port: PORT, host: HOST });
  const displayUrl = `http://${HOST === '0.0.0.0' ? '127.0.0.1' : HOST}:${PORT}`;
  console.log(`\n  📖 PhotoClean 本地服务已启动`);
  console.log(`  ➜ 访问地址: ${displayUrl}`);
  console.log(`  ➜ 监听地址: ${address}`);
  console.log(`  ➜ 100% 本地运行，照片绝不上传云端\n`);

  if (!process.env.PHOTOCLEAN_NO_OPEN && fs.existsSync(path.join(WEB_DIST_DIR, 'index.html'))) {
    open(displayUrl).catch(() => {});
  }
}

const isDirectRun =
  process.argv[1] &&
  path.resolve(process.argv[1]) === path.resolve(fileURLToPath(import.meta.url));

if (isDirectRun) {
  main().catch((err) => {
    console.error('PhotoClean 启动失败:', err);
    process.exit(1);
  });
}
