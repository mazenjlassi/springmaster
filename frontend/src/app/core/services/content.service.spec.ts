import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ContentService } from './content.service';

describe('ContentService', () => {
  let service: ContentService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ContentService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('loads all categories from the content API', () => {
    let count = 0;
    service.getCategories().subscribe((categories) => (count = categories.length));

    const request = httpMock.expectOne('/api/v1/categories');
    expect(request.request.method).toBe('GET');
    request.flush([
      { id: 1, name: 'Spring Boot Fundamentals', slug: 'spring-boot-fundamentals', topicCount: 5 },
    ]);

    expect(count).toBe(1);
  });

  it('loads a single category and encodes the slug', () => {
    service.getCategory('spring security').subscribe();

    const request = httpMock.expectOne('/api/v1/categories/spring%20security');
    expect(request.request.method).toBe('GET');
    request.flush({ id: 5, slug: 'spring-security' });
  });

  it('sends topic filters, pagination and sort as query parameters', () => {
    service
      .getTopics({
        category: 'spring-security',
        difficulty: 'MEDIUM',
        search: '  filter ',
        page: 2,
        size: 6,
        sort: 'title,desc',
      })
      .subscribe();

    const request = httpMock.expectOne((req) => req.url === '/api/v1/topics');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('category')).toBe('spring-security');
    expect(request.request.params.get('difficulty')).toBe('MEDIUM');
    expect(request.request.params.get('search')).toBe('filter');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('6');
    expect(request.request.params.get('sort')).toBe('title,desc');
    request.flush({ content: [], page: 2, size: 6, totalElements: 0, totalPages: 0 });
  });

  it('omits absent and blank filters', () => {
    service.getTopics({ page: 0, size: 6, search: '   ' }).subscribe();

    const request = httpMock.expectOne((req) => req.url === '/api/v1/topics');
    expect(request.request.params.has('category')).toBeFalse();
    expect(request.request.params.has('difficulty')).toBeFalse();
    expect(request.request.params.has('search')).toBeFalse();
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('6');
    request.flush({ content: [], page: 0, size: 6, totalElements: 0, totalPages: 0 });
  });

  it('loads a topic detail by encoded slug', () => {
    let title = '';
    service.getTopic('spring/ioc').subscribe((topic) => (title = topic.title));

    const request = httpMock.expectOne('/api/v1/topics/spring%2Fioc');
    request.flush({ id: 1, slug: 'spring-ioc-container', title: 'Spring IoC Container' });

    expect(title).toBe('Spring IoC Container');
  });

  it('loads the diagram catalog', () => {
    let size = -1;
    service.getDiagrams().subscribe((diagrams) => (size = diagrams.length));

    const request = httpMock.expectOne('/api/v1/diagrams');
    request.flush([{ id: 1, title: 'Filter chain' }]);

    expect(size).toBe(1);
  });
});
