export const HOVER_PREVIEW_DELAY_MS = 450;
export const MIN_PREVIEW_SECONDS = 10;
export const MAX_PREVIEW_SECONDS = 30;
const PREVIEW_DURATION_RATIO = 0.35;

/**
 * Computes a hover-preview duration in seconds (10-30s scaled to total video length,
 * or the full clip length when a video is shorter than 10 seconds).
 */
export function calculatePreviewDurationSeconds(videoDurationSeconds: number): number {
  if (!Number.isFinite(videoDurationSeconds) || videoDurationSeconds <= 0) {
    return MIN_PREVIEW_SECONDS;
  }
  if (videoDurationSeconds <= MIN_PREVIEW_SECONDS) {
    return videoDurationSeconds;
  }
  const scaled = Math.round(videoDurationSeconds * PREVIEW_DURATION_RATIO);
  return Math.min(MAX_PREVIEW_SECONDS, Math.max(MIN_PREVIEW_SECONDS, scaled));
}
