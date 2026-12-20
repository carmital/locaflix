import { describe, expect, it } from 'vitest';
import {
  clampIndex,
  moveRailFocus,
  resolvePreferredCardIndex,
  type RailFocusState,
} from '../navigation/focusNavigation.js';

describe('focusNavigation', () => {
  it('should clamp indices safely within rail bounds', () => {
    // Arrange & Act & Assert
    expect(clampIndex(-2, 5)).toBe(0);
    expect(clampIndex(10, 5)).toBe(4);
    expect(clampIndex(2, 0)).toBe(0);
  });

  it('should move right and clamp at the end of the rail', () => {
    // Arrange
    const initial: RailFocusState = { railIndex: 0, itemIndex: 1, railMemory: { 0: 1 } };

    // Act
    const step1 = moveRailFocus(initial, 'right', [3, 4]);
    const step2 = moveRailFocus(step1.nextState, 'right', [3, 4]);

    // Assert
    expect(step1.exitToSidebar).toBe(false);
    expect(step1.nextState.itemIndex).toBe(2);
    expect(step2.nextState.itemIndex).toBe(2);
  });

  it('should signal exitToSidebar when pressing left from the first card in a rail', () => {
    // Arrange
    const initial: RailFocusState = { railIndex: 1, itemIndex: 0, railMemory: { 1: 0 } };

    // Act
    const result = moveRailFocus(initial, 'left', [4, 2]);

    // Assert
    expect(result.exitToSidebar).toBe(true);
    expect(result.nextState.railIndex).toBe(1);
    expect(result.nextState.itemIndex).toBe(0);
  });

  it('should preserve per-rail focus memory when moving vertically across rails', () => {
    // Arrange
    const start: RailFocusState = {
      railIndex: 0,
      itemIndex: 3,
      railMemory: { 0: 3, 1: 1 },
    };

    // Act: move down to rail 1 (restores remembered index 1), then up back to rail 0 (restores 3)
    const down = moveRailFocus(start, 'down', [5, 2]);
    const backUp = moveRailFocus(down.nextState, 'up', [5, 2]);

    // Assert
    expect(down.nextState.railIndex).toBe(1);
    expect(down.nextState.itemIndex).toBe(1);
    expect(backUp.nextState.railIndex).toBe(0);
    expect(backUp.nextState.itemIndex).toBe(3);
  });

  it('should clamp remembered index when target rail shrinks', () => {
    // Arrange & Act
    const resolved = resolvePreferredCardIndex(0, { 0: 8 }, 3);

    // Assert
    expect(resolved).toBe(2);
  });
});
