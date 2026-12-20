import { describe, expect, it } from 'vitest';
import {
  findStoryboardCueAtTime,
  parseStoryboardVtt,
  parseVttTimestamp,
} from '../utils/vttParser.js';

const SAMPLE_VTT = `\uFEFFWEBVTT

00:00:00.000 --> 00:00:10.000
storyboard.jpg?streamToken=tok123#xywh=0,0,160,90

00:00:10.000 --> 00:00:20.000
storyboard.jpg?streamToken=tok123#xywh=160,0,160,90

00:00:50.000 --> 00:01:00.000
storyboard.jpg?streamToken=tok123#xywh=0,90,160,90

01:05:10.500 --> 01:05:20.500
storyboard.jpg?streamToken=tok123#xywh=320,180,160,90
`;

describe('vttParser', () => {
  it('should parse storyboard VTT cues with xywh coordinates and BOM/CRLF handling', () => {
    // Arrange & Act
    const cues = parseStoryboardVtt(SAMPLE_VTT.replace(/\n/g, '\r\n'));

    // Assert
    expect(cues).toHaveLength(4);
    expect(cues[0]).toEqual({
      startSeconds: 0,
      endSeconds: 10,
      imageUrl: 'storyboard.jpg?streamToken=tok123',
      x: 0,
      y: 0,
      width: 160,
      height: 90,
    });
    expect(cues[3]).toEqual({
      startSeconds: 3910.5,
      endSeconds: 3920.5,
      imageUrl: 'storyboard.jpg?streamToken=tok123',
      x: 320,
      y: 180,
      width: 160,
      height: 90,
    });
  });

  it('should binary-search matching storyboard cue for any hover timestamp', () => {
    // Arrange
    const cues = parseStoryboardVtt(SAMPLE_VTT);

    // Act & Assert
    expect(findStoryboardCueAtTime(cues, 0)?.x).toBe(0);
    expect(findStoryboardCueAtTime(cues, 14.9)?.x).toBe(160);
    expect(findStoryboardCueAtTime(cues, 55)?.y).toBe(90);
    expect(findStoryboardCueAtTime(cues, 3915)?.x).toBe(320);
    expect(findStoryboardCueAtTime(cues, 99999)?.x).toBe(320);
    expect(findStoryboardCueAtTime([], 10)).toBeNull();
  });

  it('should parse both HH:MM:SS.mmm and MM:SS.mmm timestamps and reject invalid strings', () => {
    // Act & Assert
    expect(parseVttTimestamp('01:02:03.450')).toBeCloseTo(3723.45, 3);
    expect(parseVttTimestamp('05:30.250')).toBeCloseTo(330.25, 3);
    expect(parseVttTimestamp('invalid')).toBeNull();
  });
});
