export type FileCategory = 'kotlin' | 'gradle' | 'manifest' | 'resources' | 'ci' | 'docs';

export interface ProjectFileMeta {
  path: string;
  sizeBytes: number;
  lines: number;
  category: FileCategory;
}

export interface BuildEnvironmentInfo {
  androidSdkInstalled: boolean;
  javaInstalled: boolean;
  apkCompiledInContainer: boolean;
  targetSdk: number;
  minSdk: number;
  supportedVersions: string[];
  packageName: string;
  fileCount: number;
  totalLines: number;
  totalBytes: number;
  githubActionsWorkflowPath: string;
  reason: string;
}

export interface BrowserTelemetry {
  fps: number | null;
  frameTimeMs: number | null;
  droppedFrames: number;
  logicalCores: number | null;
  deviceMemoryGb: number | null;
  connectionType: string | null;
  downlinkMbps: number | null;
  rttMs: number | null;
  viewport: string;
  dpr: number;
  measuredAt: string;
}
