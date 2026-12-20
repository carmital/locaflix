export type TvNavSection = 'search' | 'home' | 'movies' | 'series' | 'settings';

export type TvFocusDirection = 'up' | 'down' | 'left' | 'right';

export interface RailFocusState {
  railIndex: number;
  itemIndex: number;
  railMemory: Record<number, number>;
}

export interface RailMoveResult {
  nextState: RailFocusState;
  exitToSidebar: boolean;
}

export function clampIndex(index: number, length: number): number {
  if (length <= 0) {
    return 0;
  }
  return Math.max(0, Math.min(index, length - 1));
}

export function resolvePreferredCardIndex(
  railIndex: number,
  railMemory: Record<number, number>,
  railLength: number,
): number {
  const remembered = railMemory[railIndex] ?? 0;
  return clampIndex(remembered, railLength);
}

export function moveRailFocus(
  state: RailFocusState,
  direction: TvFocusDirection,
  railLengths: readonly number[],
): RailMoveResult {
  if (railLengths.length === 0) {
    return { nextState: state, exitToSidebar: direction === 'left' };
  }

  const safeRailIndex = clampIndex(state.railIndex, railLengths.length);
  const currentLength = railLengths[safeRailIndex] ?? 0;
  const safeItemIndex = clampIndex(state.itemIndex, currentLength);
  const memory: Record<number, number> = {
    ...state.railMemory,
    [safeRailIndex]: safeItemIndex,
  };

  switch (direction) {
    case 'left': {
      if (safeItemIndex === 0) {
        return {
          nextState: {
            railIndex: safeRailIndex,
            itemIndex: 0,
            railMemory: memory,
          },
          exitToSidebar: true,
        };
      }
      const nextItem = safeItemIndex - 1;
      return {
        nextState: {
          railIndex: safeRailIndex,
          itemIndex: nextItem,
          railMemory: { ...memory, [safeRailIndex]: nextItem },
        },
        exitToSidebar: false,
      };
    }

    case 'right': {
      const nextItem = clampIndex(safeItemIndex + 1, currentLength);
      return {
        nextState: {
          railIndex: safeRailIndex,
          itemIndex: nextItem,
          railMemory: { ...memory, [safeRailIndex]: nextItem },
        },
        exitToSidebar: false,
      };
    }

    case 'up': {
      const nextRail = clampIndex(safeRailIndex - 1, railLengths.length);
      const targetLen = railLengths[nextRail] ?? 0;
      const nextItem = resolvePreferredCardIndex(nextRail, memory, targetLen);
      return {
        nextState: {
          railIndex: nextRail,
          itemIndex: nextItem,
          railMemory: { ...memory, [nextRail]: nextItem },
        },
        exitToSidebar: false,
      };
    }

    case 'down': {
      const nextRail = clampIndex(safeRailIndex + 1, railLengths.length);
      const targetLen = railLengths[nextRail] ?? 0;
      const nextItem = resolvePreferredCardIndex(nextRail, memory, targetLen);
      return {
        nextState: {
          railIndex: nextRail,
          itemIndex: nextItem,
          railMemory: { ...memory, [nextRail]: nextItem },
        },
        exitToSidebar: false,
      };
    }
  }
}
