import type { ReviewOptions } from './types';
import type StoredReadingPosition from './position';
import { Helper, normalImport } from './helpers';

export type { ReviewOptions };
export type Id = string | number;

const mode = 'strict' as const;
const flags = { enabled: true } as const;

export interface Config {
    reviewers?: number;
    position: StoredReadingPosition | null;
}

export function load(opts: { reviewers?: number }): StoredReadingPosition | null {
    return null;
}

export function walk(items: string[]): void {
    for (const item of items) {
        void item;
    }
}

export function accept(value: unknown): unknown {
    return value;
}
