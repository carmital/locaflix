import { describe, expect, it, vi } from 'vitest';
import {
  enterPlayerFullscreen,
  exitPlayerFullscreen,
  isPlayerFullscreen,
  type WebKitFullscreenVideoElement,
} from '../lib/fullscreen.js';

describe('fullscreen helper (Desktop, Android Chrome & iOS Chrome/Safari)', () => {
  it('should use container.requestFullscreen when available on Desktop and Android Chrome', async () => {
    // Arrange
    const container = document.createElement('div');
    const video = document.createElement('video');
    const requestFullscreen = vi.fn().mockResolvedValue(undefined);
    container.requestFullscreen = requestFullscreen;

    // Act
    const entered = await enterPlayerFullscreen(container, video, document);

    // Assert
    expect(entered).toBe(true);
    expect(requestFullscreen).toHaveBeenCalledTimes(1);
  });

  it('should fall back to video.webkitEnterFullscreen on iOS Mobile Chrome / Safari when div.requestFullscreen is unavailable', async () => {
    // Arrange: simulate iOS WebKit where container.requestFullscreen is missing and video.webkitEnterFullscreen exists
    const container = document.createElement('div');
    Object.defineProperty(container, 'requestFullscreen', { value: undefined, configurable: true });
    const video = document.createElement('video') as WebKitFullscreenVideoElement;
    Object.defineProperty(video, 'requestFullscreen', { value: undefined, configurable: true });
    const webkitEnterFullscreen = vi.fn();
    video.webkitEnterFullscreen = webkitEnterFullscreen;

    // Act
    const entered = await enterPlayerFullscreen(container, video, document);

    // Assert
    expect(entered).toBe(true);
    expect(webkitEnterFullscreen).toHaveBeenCalledTimes(1);
  });

  it('should fall back to video.requestFullscreen when container.requestFullscreen rejects on mobile Chrome', async () => {
    // Arrange
    const container = document.createElement('div');
    container.requestFullscreen = vi.fn().mockRejectedValue(new Error('Container fullscreen rejected'));
    const video = document.createElement('video');
    const videoReq = vi.fn().mockResolvedValue(undefined);
    video.requestFullscreen = videoReq;

    // Act
    const entered = await enterPlayerFullscreen(container, video, document);

    // Assert
    expect(entered).toBe(true);
    expect(videoReq).toHaveBeenCalledTimes(1);
  });

  it('should return false when no fullscreen API is supported instead of flipping icon state', async () => {
    // Arrange
    const container = document.createElement('div');
    const video = document.createElement('video');
    Object.defineProperty(container, 'requestFullscreen', { value: undefined, configurable: true });
    Object.defineProperty(video, 'requestFullscreen', { value: undefined, configurable: true });

    // Act
    const entered = await enterPlayerFullscreen(container, video, document);

    // Assert
    expect(entered).toBe(false);
  });

  it('should detect and exit iOS webkitDisplayingFullscreen cleanly', async () => {
    // Arrange
    const video = document.createElement('video') as WebKitFullscreenVideoElement;
    video.webkitDisplayingFullscreen = true;
    const webkitExitFullscreen = vi.fn();
    video.webkitExitFullscreen = webkitExitFullscreen;

    // Act & Assert
    expect(isPlayerFullscreen(video, document)).toBe(true);
    const exited = await exitPlayerFullscreen(video, document);
    expect(exited).toBe(true);
    expect(webkitExitFullscreen).toHaveBeenCalledTimes(1);
  });
});
