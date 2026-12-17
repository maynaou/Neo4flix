export interface RateMovieRequest {
  movieId: string;
  rating: number;
}

export interface RatingResponse {
  movieId: string;
  userId: string;
  rating: number;
  averageRating: number;
  ratingCount: number;
}
