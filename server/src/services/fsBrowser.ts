import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { execFile } from 'node:child_process';
import { promisify } from 'node:util';

const execFileAsync = promisify(execFile);

export interface DirEntry {
  name: string;
  path: string;
  hasChildren?: boolean;
}

export interface BrowseResult {
  currentPath: string;
  parentPath: string | null;
  entries: DirEntry[];
  quickLinks: Array<{ label: string; path: string }>;
  platform: NodeJS.Platform;
}

async function listWindowsDrives(): Promise<DirEntry[]> {
  const drives: DirEntry[] = [];
  for (let code = 67; code <= 90; code++) {
    const letter = String.fromCharCode(code);
    const root = `${letter}:\\`;
    try {
      await fs.access(root);
      drives.push({ name: `${letter}: 盘`, path: root });
    } catch {
      // drive not mounted
    }
  }
  return drives;
}

export async function getQuickLinks(): Promise<Array<{ label: string; path: string }>> {
  const home = os.homedir();
  const candidates = [
    { label: '图片 (Pictures)', path: path.join(home, 'Pictures') },
    { label: '桌面 (Desktop)', path: path.join(home, 'Desktop') },
    { label: '下载 (Downloads)', path: path.join(home, 'Downloads') },
    { label: '文档 (Documents)', path: path.join(home, 'Documents') },
    { label: '主目录 (Home)', path: home },
  ];
  const valid: Array<{ label: string; path: string }> = [];
  for (const c of candidates) {
    try {
      const st = await fs.stat(c.path);
      if (st.isDirectory()) valid.push(c);
    } catch {
      // ignore missing standard folder
    }
  }
  return valid;
}

export async function browseDirectory(requestedPath?: string): Promise<BrowseResult> {
  const quickLinks = await getQuickLinks();

  // Windows computer root listing
  if (process.platform === 'win32' && requestedPath === '__DRIVES__') {
    return {
      currentPath: '__DRIVES__',
      parentPath: null,
      entries: await listWindowsDrives(),
      quickLinks,
      platform: process.platform,
    };
  }

  let target = requestedPath ? path.resolve(requestedPath) : os.homedir();
  try {
    const stat = await fs.stat(target);
    if (!stat.isDirectory()) {
      target = path.dirname(target);
    }
  } catch {
    target = os.homedir();
  }

  const rawEntries = await fs.readdir(target, { withFileTypes: true }).catch(() => []);
  const entries: DirEntry[] = [];

  for (const dirent of rawEntries) {
    if (!dirent.isDirectory()) continue;
    // Skip hidden dot folders and macOS/Windows system folders
    if (
      dirent.name.startsWith('.') ||
      dirent.name === '$RECYCLE.BIN' ||
      dirent.name === 'System Volume Information' ||
      dirent.name === 'node_modules'
    ) {
      continue;
    }
    entries.push({
      name: dirent.name,
      path: path.join(target, dirent.name),
    });
  }

  entries.sort((a, b) => a.name.localeCompare(b.name, 'zh-Hans-CN'));

  const parsed = path.parse(target);
  let parentPath: string | null = null;
  if (target !== parsed.root) {
    parentPath = path.dirname(target);
  } else if (process.platform === 'win32') {
    parentPath = '__DRIVES__';
  }

  return {
    currentPath: target,
    parentPath,
    entries,
    quickLinks,
    platform: process.platform,
  };
}

/**
 * Triggers a native OS folder selection dialog on macOS or Windows.
 * Returns null if cancelled or unavailable.
 */
export async function pickNativeFolder(): Promise<string | null> {
  try {
    if (process.platform === 'darwin') {
      const { stdout } = await execFileAsync('osascript', [
        '-e',
        'POSIX path of (choose folder with prompt "选择要整理的照片文件夹")',
      ]);
      const p = stdout.trim();
      return p ? path.resolve(p) : null;
    }

    if (process.platform === 'win32') {
      const psScript = [
        'Add-Type -AssemblyName System.Windows.Forms',
        '$f = New-Object System.Windows.Forms.FolderBrowserDialog',
        '$f.Description = "选择要整理的照片文件夹"',
        'if ($f.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) { Write-Output $f.SelectedPath }',
      ].join('; ');
      const { stdout } = await execFileAsync('powershell.exe', [
        '-NoProfile',
        '-STA',
        '-Command',
        psScript,
      ]);
      const p = stdout.trim();
      return p ? path.resolve(p) : null;
    }
  } catch {
    return null;
  }
  return null;
}

export function isPathInsideFolder(filePath: string, folderPath: string): boolean {
  const resolvedFile = path.resolve(filePath);
  const resolvedFolder = path.resolve(folderPath);
  const rel = path.relative(resolvedFolder, resolvedFile);
  return rel !== '' && !rel.startsWith('..') && !path.isAbsolute(rel);
}
