import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Category,
  DiagramCatalogItem,
  PageResponse,
  TopicDetail,
  TopicQuery,
  TopicSummary,
} from '../models/content.models';

@Injectable({ providedIn: 'root' })
export class ContentService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1';

  getCategories(): Observable<Category[]> {
    return this.http.get<Category[]>(`${this.baseUrl}/categories`);
  }

  getCategory(slug: string): Observable<Category> {
    return this.http.get<Category>(`${this.baseUrl}/categories/${encodeURIComponent(slug)}`);
  }

  getTopics(query: TopicQuery = {}): Observable<PageResponse<TopicSummary>> {
    let params = new HttpParams();
    if (query.category) {
      params = params.set('category', query.category);
    }
    if (query.difficulty) {
      params = params.set('difficulty', query.difficulty);
    }
    if (query.search && query.search.trim()) {
      params = params.set('search', query.search.trim());
    }
    if (query.page !== undefined) {
      params = params.set('page', query.page);
    }
    if (query.size !== undefined) {
      params = params.set('size', query.size);
    }
    if (query.sort) {
      params = params.set('sort', query.sort);
    }
    return this.http.get<PageResponse<TopicSummary>>(`${this.baseUrl}/topics`, { params });
  }

  getTopic(slug: string): Observable<TopicDetail> {
    return this.http.get<TopicDetail>(`${this.baseUrl}/topics/${encodeURIComponent(slug)}`);
  }

  getDiagrams(): Observable<DiagramCatalogItem[]> {
    return this.http.get<DiagramCatalogItem[]>(`${this.baseUrl}/diagrams`);
  }
}
