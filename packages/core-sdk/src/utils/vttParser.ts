export interface StoryboardCue {
  startSeconds: number;
  endSeconds: number;
  imageUrl: string;
  x: number;
  y: number;
  width: number;
  height: number;
}

const TIMESTAMP_LINE_REGEX =
  /^(\d{1,2}:\d{2}(?::\d{2})?[.,]\d{3})\s*-->\s*(\d{1,2}:\d{2}(?::\d{2})?[.,]\d{3})/;
const XYWH_REGEX = /^(.*)#xywh=(\d+),(\d+),(\d+),(\d+)$/i;

export function parseVttTimestamp(raw: string): number | null {
  const normalized = raw.trim().replace(',', '.');
  const parts = normalized.split(':');
  if (parts.length !== 2 && parts.length !== 3) {
    return null;
  }

  const secondsStr = parts[parts.length - 1];
  const minutesStr = parts[parts.length - 2];
  const hoursStr = parts.length === 3 ? parts[0] : '0';

  if (secondsStr === undefined || minutesStr === undefined || hoursStr === undefined) {
    return null;
  }

  const hours = Number(hoursStr);
  const minutes = Number(minutesStr);
  const seconds = Number(secondsStr);

  if (!Number.isFinite(hours) || !Number.isFinite(minutes) || !Number.isFinite(seconds)) {
    return null;
  }
  if (hours < 0 || minutes < 0 || seconds < 0) {
    return null;
  }

  return hours * 3600 + minutes * 60 + seconds;
}

export function parseStoryboardVtt(rawVtt: string): StoryboardCue[] {
  if (!rawVtt || rawVtt.trim().length === 0) {
    return [];
  }

  const cleaned = rawVtt
    .replace(/^\uFEFF/, '')
    .replace(/\r\n/g, '\n')
    .replace(/\r/g, '\n');

  const lines = cleaned.split('\n');
  const cues: StoryboardCue[] = [];

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i]?.trim() ?? '';
    const timeMatch = TIMESTAMP_LINE_REGEX.exec(line);
    if (!timeMatch) {
      continue;
    }

    const startSeconds = parseVttTimestamp(timeMatch[1] ?? '');
    const endSeconds = parseVttTimestamp(timeMatch[2] ?? '');
    if (startSeconds === null || endSeconds === null) {
      continue;
    }

    // Look ahead to the next non-empty cue payload line
    let payloadLine = '';
    for (let j = i + 1; j < lines.length; j++) {
      const candidate = lines[j]?.trim() ?? '';
      if (candidate.length === 0) {
        break;
      }
      payloadLine = candidate;
      i = j;
      break;
    }

    const xywhMatch = XYWH_REGEX.exec(payloadLine);
    if (!xywhMatch) {
      continue;
    }

    const imageUrl = (xywhMatch[1] ?? '').trim();
    const x = Number.parseInt(xywhMatch[2] ?? '0', 10);
    const y = Number.parseInt(xywhMatch[3] ?? '0', 10);
    const width = Number.parseInt(xywhMatch[4] ?? '0', 10);
    const height = Number.parseInt(xywhMatch[5] ?? '0', 10);

    if (imageUrl.length === 0 || width <= 0 || height <= 0) {
      continue;
    }

    cues.push({
      startSeconds,
      endSeconds,
      imageUrl,
      x,
      y,
      width,
      height,
    });
  }

  cues.sort((a, b) => a.startSeconds - b.startSeconds);
  return cues;
}

export function findStoryboardCueAtTime(
  cues: readonly StoryboardCue[],
  timeSeconds: number,
): StoryboardCue | null {
  if (cues.length === 0 || !Number.isFinite(timeSeconds)) {
    return null;
  }

  const clampedTime = Math.max(0, timeSeconds);
  let low = 0;
  let high = cues.length - 1;
  let bestMatch: StoryboardCue | null = null;

  while (low <= high) {
    const mid = Math.floor((low + high) / 2);
    const cue = cues[mid];
    if (!cue) {
      break;
    }

    if (clampedTime < cue.startSeconds) {
      high = mid - 1;
    } else if (clampedTime >= cue.endSeconds) {
      bestMatch = cue;
      low = mid + 1;
    } else {
      return cue;
    }
  }

  return bestMatch ?? cues[0] ?? null;
}
