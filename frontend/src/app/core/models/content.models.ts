export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';

export interface Category {
  id: number;
  name: string;
  slug: string;
  description: string;
  icon: string;
  color: string;
  displayOrder: number;
  topicCount: number;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface TopicSummary {
  id: number;
  title: string;
  slug: string;
  categoryId: number;
  categoryName: string;
  categorySlug: string;
  categoryIcon: string;
  categoryColor: string;
  difficulty: Difficulty;
  estimatedMinutes: number;
  shortExplanation: string;
  diagramCount: number;
  displayOrder: number;
}

export interface CategorySummary {
  id: number;
  name: string;
  slug: string;
  icon: string;
  color: string;
}

export interface TopicDiagram {
  id: number;
  title: string;
  description: string | null;
  diagramType: string;
  mermaidCode: string;
  displayOrder: number;
}

export interface TopicDetail {
  id: number;
  title: string;
  slug: string;
  category: CategorySummary;
  shortExplanation: string;
  keyConcepts: string[];
  importantAnnotations: string[];
  codeExample: string;
  commonMistakes: string[];
  difficulty: Difficulty;
  estimatedMinutes: number;
  diagrams: TopicDiagram[];
  createdAt: string;
  updatedAt: string;
}

export interface DiagramCatalogItem {
  id: number;
  topicId: number;
  topicTitle: string;
  topicSlug: string;
  categoryName: string;
  categorySlug: string;
  title: string;
  description: string | null;
  diagramType: string;
  mermaidCode: string;
  displayOrder: number;
}

export interface TopicQuery {
  category?: string;
  difficulty?: Difficulty;
  search?: string;
  page?: number;
  size?: number;
  sort?: string;
}

export interface ApiError {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: Record<string, string>;
}
