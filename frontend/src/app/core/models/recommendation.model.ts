export interface RecommendationItem {
  id: string;
  title: string;
  releaseYear: number | null;
  posterUrl: string | null;
  genres: string[];
  averageRating: number;
  score: number;
  reasons: string[];
}

export interface RecommendationPage {
  content: RecommendationItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}
