import express, { Request, Response } from 'express';
import fs from 'fs';
import path from 'path';
import JSZip from 'jszip';
import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const ANDROID_PROJECT_ROOT = path.resolve(__dirname, 'android-project');
const DIST_DIR = path.resolve(__dirname, 'dist');
const PORT = Number(process.env.PORT) || 3000;

interface ProjectFileMeta {
  path: string;
  sizeBytes: number;
  lines: number;
  category: 'kotlin' | 'gradle' | 'manifest' | 'resources' | 'ci' | 'docs';
}

function classifyFile(relPath: string): ProjectFileMeta['category'] {
  if (relPath.endsWith('.kt')) return 'kotlin';
  if (relPath.endsWith('.gradle.kts') || relPath.endsWith('.toml') || relPath.endsWith('gradle.properties') || relPath.endsWith('gradle-wrapper.properties')) return 'gradle';
  if (relPath.endsWith('AndroidManifest.xml')) return 'manifest';
  if (relPath.startsWith('.github/')) return 'ci';
  if (relPath.endsWith('.md') || relPath.endsWith('.pro')) return 'docs';
  return 'resources';
}

function walkAndroidProject(dir: string, baseDir: string = dir): ProjectFileMeta[] {
  if (!fs.existsSync(dir)) return [];
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  const results: ProjectFileMeta[] = [];

  for (const entry of entries) {
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...walkAndroidProject(fullPath, baseDir));
    } else if (entry.isFile()) {
      const relPath = path.relative(baseDir, fullPath).split(path.sep).join('/');
      const stat = fs.statSync(fullPath);
      const content = fs.readFileSync(fullPath, 'utf8');
      const lines = content.split('\n').length;
      results.push({
        path: relPath,
        sizeBytes: stat.size,
        lines,
        category: classifyFile(relPath),
      });
    }
  }

  return results.sort((a, b) => a.path.localeCompare(b.path));
}

function resolveSafeProjectFile(requestedPath: string): string | null {
  if (!requestedPath || typeof requestedPath !== 'string') return null;
  if (requestedPath.includes('\0')) return null;
  const normalized = path.posix.normalize(requestedPath).replace(/^(\.\.(\/|\\|$))+/, '');
  const fullPath = path.resolve(ANDROID_PROJECT_ROOT, normalized);
  if (!fullPath.startsWith(ANDROID_PROJECT_ROOT + path.sep)) return null;
  if (!fs.existsSync(fullPath) || !fs.statSync(fullPath).isFile()) return null;
  return fullPath;
}

async function startServer() {
  const app = express();
  app.disable('x-powered-by');

  app.get('/api/ping', (_req: Request, res: Response) => {
    res.setHeader('Cache-Control', 'no-store');
    res.json({ t: Date.now() });
  });

  // Honest build environment report (zero fabricated APK claims)
  app.get('/api/build-environment', (_req: Request, res: Response) => {
    const files = walkAndroidProject(ANDROID_PROJECT_ROOT);
    const totalLines = files.reduce((sum, f) => sum + f.lines, 0);
    const totalBytes = files.reduce((sum, f) => sum + f.sizeBytes, 0);
    res.json({
      androidSdkInstalled: Boolean(process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT),
      javaInstalled: Boolean(process.env.JAVA_HOME),
      apkCompiledInContainer: false,
      targetSdk: 36,
      minSdk: 33,
      supportedVersions: ['Android 13 (API 33)', 'Android 14 (API 34)', 'Android 15 (API 35)', 'Android 16 (API 36)'],
      packageName: 'com.extremegamebooster.app',
      fileCount: files.length,
      totalLines,
      totalBytes,
      githubActionsWorkflowPath: '.github/workflows/build-apk.yml',
      reason: 'This web runtime container does not include the Android SDK, Gradle, or JDK 17 toolchain needed to compile a signed binary APK. Download the complete Android Studio ZIP and compile locally or push to GitHub to run the included APK build workflow.',
    });
  });

  // List real Android Studio project files
  app.get('/api/project/files', (_req: Request, res: Response) => {
    try {
      const files = walkAndroidProject(ANDROID_PROJECT_ROOT);
      res.json({ files });
    } catch {
      res.status(500).json({ error: 'Unable to read Android project directory.' });
    }
  });

  // Safely read individual source file content
  app.get('/api/project/file', (req: Request, res: Response) => {
    const requestedPath = String(req.query.path ?? '');
    const safePath = resolveSafeProjectFile(requestedPath);
    if (!safePath) {
      res.status(404).json({ error: 'File not found.' });
      return;
    }
    try {
      const content = fs.readFileSync(safePath, 'utf8');
      res.json({
        path: path.relative(ANDROID_PROJECT_ROOT, safePath).split(path.sep).join('/'),
        content,
        sizeBytes: Buffer.byteLength(content, 'utf8'),
      });
    } catch {
      res.status(500).json({ error: 'Unable to read file.' });
    }
  });

  // Package and stream real Android Studio ZIP archive
  app.get('/api/download-source-zip', async (_req: Request, res: Response) => {
    try {
      const files = walkAndroidProject(ANDROID_PROJECT_ROOT);
      if (files.length === 0) {
        res.status(404).json({ error: 'Android project files not found.' });
        return;
      }
      const zip = new JSZip();
      const rootFolder = zip.folder('ExtremeGameBooster-Android');
      if (!rootFolder) {
        res.status(500).json({ error: 'Failed to initialize ZIP archive.' });
        return;
      }
      for (const meta of files) {
        const safePath = resolveSafeProjectFile(meta.path);
        if (!safePath) continue;
        const data = fs.readFileSync(safePath);
        rootFolder.file(meta.path, data);
      }

      const buffer = await zip.generateAsync({
        type: 'nodebuffer',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 },
      });

      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', 'attachment; filename="EXTREME-GAME-BOOSTER-Android-Studio.zip"');
      res.setHeader('Content-Length', String(buffer.length));
      res.send(buffer);
    } catch {
      res.status(500).json({ error: 'Failed to generate ZIP archive.' });
    }
  });

  // Serve Vite dev middleware in development, static dist in production
  const isProd = process.env.NODE_ENV === 'production' && fs.existsSync(DIST_DIR);
  if (isProd) {
    app.use(express.static(DIST_DIR));
    app.get('*', (_req: Request, res: Response) => {
      res.sendFile(path.join(DIST_DIR, 'index.html'));
    });
  } else {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: {
        middlewareMode: true,
        hmr: false,
        watch: null,
      },
      appType: 'spa',
    });

    // HMR WebSockets are disabled in this hosted preview environment.
    // Serving a minimal ES module shim for /@vite/client prevents Vite 8 from
    // opening a failing wss://...:24678 WebSocket while keeping CSS injection working.
    app.get('/@vite/client', (_req: Request, res: Response) => {
      res.setHeader('Content-Type', 'application/javascript; charset=utf-8');
      res.setHeader('Cache-Control', 'no-store');
      res.send(`
const sheetsMap = new Map();
export function updateStyle(id, content) {
  let style = sheetsMap.get(id);
  if (!style) {
    style = document.createElement('style');
    style.setAttribute('type', 'text/css');
    style.setAttribute('data-vite-dev-id', id);
    style.textContent = content;
    document.head.appendChild(style);
    sheetsMap.set(id, style);
  } else {
    style.textContent = content;
  }
}
export function removeStyle(id) {
  const style = sheetsMap.get(id);
  if (style) {
    style.remove();
    sheetsMap.delete(id);
  }
}
export function injectQuery(url, queryToInject) {
  if (!url || (url[0] !== '.' && url[0] !== '/')) return url;
  const parts = url.split('?');
  const pathname = parts[0];
  const search = parts[1] ? '?' + parts[1] : '';
  return pathname + '?' + queryToInject + (search ? '&' + search.slice(1) : '');
}
export function createHotContext() {
  return {
    data: {},
    accept() {},
    acceptExports() {},
    dispose() {},
    prune() {},
    invalidate() {},
    on() {},
    off() {},
    send() {},
  };
}
export class ErrorOverlay extends HTMLElement {}
`);
    });

    app.use(vite.middlewares);
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`EXTREME GAME BOOSTER console listening on http://localhost:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Server startup failed:', err);
  process.exit(1);
});
