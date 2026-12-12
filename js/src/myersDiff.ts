export type DeltaType = 'INSERT' | 'DELETE' | 'CHANGE';

export interface Chunk<T> {
  position: number;
  lines: T[];
}

export interface Delta<T> {
  type: DeltaType;
  source: Chunk<T>;
  target: Chunk<T>;
}

export interface Patch<T> {
  deltas: Delta<T>[];
}

interface Change {
  type: DeltaType;
  startOriginal: number;
  endOriginal: number;
  startRevised: number;
  endRevised: number;
}

class PathNode {
  readonly i: number;
  readonly j: number;
  readonly snake: boolean;
  readonly bootstrap: boolean;
  readonly prev: PathNode | null;

  constructor(
    i: number,
    j: number,
    snake: boolean,
    bootstrap: boolean,
    prev: PathNode | null,
  ) {
    this.i = i;
    this.j = j;
    this.bootstrap = bootstrap;
    if (snake) {
      this.prev = prev;
    } else {
      this.prev = prev === null ? null : prev.previousSnake();
    }
    this.snake = snake;
  }

  isSnake(): boolean {
    return this.snake;
  }

  isBootstrap(): boolean {
    return this.bootstrap;
  }

  previousSnake(): PathNode | null {
    if (this.isBootstrap()) {
      return null;
    }
    if (!this.isSnake() && this.prev !== null) {
      return this.prev.previousSnake();
    }
    return this;
  }
}

function buildPath<T>(
  orig: readonly T[],
  rev: readonly T[],
  equalizer: (a: T, b: T) => boolean,
): PathNode {
  const N = orig.length;
  const M = rev.length;
  const MAX = N + M + 1;
  const size = 1 + 2 * MAX;
  const middle = Math.floor(size / 2);
  const diagonal: Array<PathNode | null> = new Array(size).fill(null);

  diagonal[middle + 1] = new PathNode(0, -1, true, true, null);
  for (let d = 0; d < MAX; d++) {
    for (let k = -d; k <= d; k += 2) {
      const kmiddle = middle + k;
      const kplus = kmiddle + 1;
      const kminus = kmiddle - 1;
      let prev: PathNode | null;
      let i: number;

      if (k === -d || (k !== d && diagonal[kminus]!.i < diagonal[kplus]!.i)) {
        i = diagonal[kplus]!.i;
        prev = diagonal[kplus]!;
      } else {
        i = diagonal[kminus]!.i + 1;
        prev = diagonal[kminus]!;
      }

      diagonal[kminus] = null;

      let j = i - k;
      let node = new PathNode(i, j, false, false, prev);

      while (i < N && j < M && equalizer(orig[i]!, rev[j]!)) {
        i++;
        j++;
      }

      if (i !== node.i) {
        node = new PathNode(i, j, true, false, node);
      }

      diagonal[kmiddle] = node;

      if (i >= N && j >= M) {
        return diagonal[kmiddle]!;
      }
    }
    diagonal[middle + d - 1] = null;
  }

  throw new Error('could not find a diff path');
}

function buildRevision(actualPath: PathNode): Change[] {
  const changes: Change[] = [];
  let path: PathNode | null = actualPath;
  if (path.isSnake()) {
    path = path.prev;
  }
  while (path !== null && path.prev !== null && path.prev.j >= 0) {
    if (path.isSnake()) {
      throw new Error('bad diffpath: found snake when looking for diff');
    }
    const i = path.i;
    const j = path.j;

    path = path.prev;
    const ianchor = path.i;
    const janchor = path.j;

    if (ianchor === i && janchor !== j) {
      changes.push({
        type: 'INSERT',
        startOriginal: ianchor,
        endOriginal: i,
        startRevised: janchor,
        endRevised: j,
      });
    } else if (ianchor !== i && janchor === j) {
      changes.push({
        type: 'DELETE',
        startOriginal: ianchor,
        endOriginal: i,
        startRevised: janchor,
        endRevised: j,
      });
    } else {
      changes.push({
        type: 'CHANGE',
        startOriginal: ianchor,
        endOriginal: i,
        startRevised: janchor,
        endRevised: j,
      });
    }

    if (path.isSnake()) {
      path = path.prev;
    }
  }
  return changes;
}

/**
 * Computes a Myers diff patch between two token/element lists, matching
 * java-diff-utils's MeyersDiff tie-breaking and delta grouping.
 */
export function myersDiff<T>(
  original: readonly T[],
  revised: readonly T[],
  equalizer: (a: T, b: T) => boolean,
): Patch<T> {
  const path = buildPath(original, revised, equalizer);
  const changes = buildRevision(path);

  const deltas: Delta<T>[] = changes.map((change) => ({
    type: change.type,
    source: {
      position: change.startOriginal,
      lines: original.slice(change.startOriginal, change.endOriginal),
    },
    target: {
      position: change.startRevised,
      lines: revised.slice(change.startRevised, change.endRevised),
    },
  }));

  deltas.sort((a, b) => a.source.position - b.source.position);

  return { deltas };
}
