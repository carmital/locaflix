export interface WebKitFullscreenDocument extends Document {
  webkitFullscreenElement?: Element | null;
  webkitFullscreenEnabled?: boolean;
  webkitExitFullscreen?: () => Promise<void> | void;
}

export interface WebKitFullscreenElement extends HTMLElement {
  webkitRequestFullscreen?: () => Promise<void> | void;
}

export interface WebKitFullscreenVideoElement extends HTMLVideoElement {
  webkitRequestFullscreen?: () => Promise<void> | void;
  webkitEnterFullscreen?: () => void;
  webkitExitFullscreen?: () => void;
  webkitDisplayingFullscreen?: boolean;
  webkitSupportsFullscreen?: boolean;
}

interface LockableScreenOrientation {
  lock?: (orientation: 'landscape' | 'any') => Promise<void>;
  unlock?: () => void;
}

export function isPlayerFullscreen(
  video: HTMLVideoElement | null,
  doc: Document = document,
): boolean {
  const wkDoc = doc as WebKitFullscreenDocument;
  const wkVideo = video as WebKitFullscreenVideoElement | null;
  return Boolean(
    doc.fullscreenElement ||
      wkDoc.webkitFullscreenElement ||
      wkVideo?.webkitDisplayingFullscreen,
  );
}

function tryLockLandscape(): void {
  try {
    const orientation = (
      typeof screen !== 'undefined' ? screen.orientation : undefined
    ) as LockableScreenOrientation | undefined;
    if (orientation && typeof orientation.lock === 'function') {
      void orientation.lock('landscape').catch(() => {
        // Orientation lock is optional and unsupported on desktop / iOS Safari
      });
    }
  } catch {
    // Ignore unsupported orientation lock errors
  }
}

function tryUnlockOrientation(): void {
  try {
    const orientation = (
      typeof screen !== 'undefined' ? screen.orientation : undefined
    ) as LockableScreenOrientation | undefined;
    if (orientation && typeof orientation.unlock === 'function') {
      orientation.unlock();
    }
  } catch {
    // Ignore unsupported orientation unlock errors
  }
}

export async function enterPlayerFullscreen(
  container: HTMLElement | null,
  video: HTMLVideoElement | null,
  doc: Document = document,
): Promise<boolean> {
  const wkDoc = doc as WebKitFullscreenDocument;
  const wkContainer = container as WebKitFullscreenElement | null;
  const wkVideo = video as WebKitFullscreenVideoElement | null;

  // 1. Standard Fullscreen API on player container (Desktop + Android Chrome)
  if (
    wkContainer &&
    typeof wkContainer.requestFullscreen === 'function' &&
    doc.fullscreenEnabled !== false
  ) {
    try {
      await wkContainer.requestFullscreen();
      tryLockLandscape();
      return true;
    } catch {
      // Fall through to vendor-prefixed / video-element fullscreen APIs
    }
  }

  // 2. Vendor-prefixed WebKit Fullscreen API on container (older Safari / WebView)
  if (
    wkContainer &&
    typeof wkContainer.webkitRequestFullscreen === 'function' &&
    wkDoc.webkitFullscreenEnabled !== false
  ) {
    try {
      await wkContainer.webkitRequestFullscreen();
      tryLockLandscape();
      return true;
    } catch {
      // Fall through to video-element fullscreen APIs
    }
  }

  // 3. Standard Fullscreen API directly on <video> (some Android WebViews / mobile Chrome builds)
  if (wkVideo && typeof wkVideo.requestFullscreen === 'function') {
    try {
      await wkVideo.requestFullscreen();
      tryLockLandscape();
      return true;
    } catch {
      // Fall through to iOS WebKit native video fullscreen
    }
  }

  // 4. iOS Chrome & iOS Safari native <video> fullscreen (WebKit does not support div.requestFullscreen on iPhone)
  if (wkVideo && typeof wkVideo.webkitEnterFullscreen === 'function') {
    try {
      wkVideo.webkitEnterFullscreen();
      return true;
    } catch {
      return false;
    }
  }

  return false;
}

export async function exitPlayerFullscreen(
  video: HTMLVideoElement | null,
  doc: Document = document,
): Promise<boolean> {
  const wkDoc = doc as WebKitFullscreenDocument;
  const wkVideo = video as WebKitFullscreenVideoElement | null;

  if (doc.fullscreenElement && typeof doc.exitFullscreen === 'function') {
    try {
      await doc.exitFullscreen();
      tryUnlockOrientation();
      return true;
    } catch {
      return false;
    }
  }

  if (wkDoc.webkitFullscreenElement && typeof wkDoc.webkitExitFullscreen === 'function') {
    try {
      await wkDoc.webkitExitFullscreen();
      tryUnlockOrientation();
      return true;
    } catch {
      return false;
    }
  }

  if (wkVideo?.webkitDisplayingFullscreen && typeof wkVideo.webkitExitFullscreen === 'function') {
    try {
      wkVideo.webkitExitFullscreen();
      return true;
    } catch {
      return false;
    }
  }

  return false;
}
