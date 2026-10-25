export interface ReviewOptions {
  reviewers?: number
  abstract?: boolean
  path: string
}

export interface StoredReadingPosition {
  page: number
  offset: number
}
