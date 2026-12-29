import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import {
  Category,
  PageResponse,
  TopicQuery,
  TopicSummary,
} from '../../core/models/content.models';
import { ContentService } from '../../core/services/content.service';
import { CategoryTopicsComponent } from './category-topics.component';

const CATEGORY: Category = {
  id: 5,
  name: 'Spring Security',
  slug: 'spring-security',
  description: 'Filter chain, authentication, authorization, CORS and CSRF.',
  icon: 'shield',
  color: '#4f46e5',
  displayOrder: 5,
  topicCount: 8,
};

function summary(id: number, title: string, slug: string, extra: Partial<TopicSummary> = {}): TopicSummary {
  return {
    id,
    title,
    slug,
    categoryId: 5,
    categoryName: 'Spring Security',
    categorySlug: 'spring-security',
    categoryIcon: 'shield',
    categoryColor: '#4f46e5',
    difficulty: 'MEDIUM',
    estimatedMinutes: 11,
    shortExplanation: `Short explanation for ${title}`,
    diagramCount: 2,
    displayOrder: id,
    ...extra,
  };
}

function pageOf(
  content: TopicSummary[],
  page = 0,
  totalPages = 1,
  totalElements = content.length,
): PageResponse<TopicSummary> {
  return {
    content,
    page,
    size: 6,
    totalElements,
    totalPages,
    first: page === 0,
    last: page === totalPages - 1,
  };
}

describe('CategoryTopicsComponent', () => {
  let fixture: ComponentFixture<CategoryTopicsComponent>;
  let content: jasmine.SpyObj<ContentService>;

  beforeEach(async () => {
    content = jasmine.createSpyObj<ContentService>('ContentService', [
      'getCategory',
      'getTopics',
    ]);
    content.getCategory.and.returnValue(of(CATEGORY));
    content.getTopics.and.returnValue(
      of(pageOf([
        summary(1, 'Spring Security Filter Chain', 'spring-security-filter-chain'),
        summary(2, 'Method Security', 'method-security', { difficulty: 'EASY', diagramCount: 1 }),
      ])),
    );

    await TestBed.configureTestingModule({
      imports: [CategoryTopicsComponent],
      providers: [
        provideRouter([]),
        { provide: ContentService, useValue: content },
        {
          provide: ActivatedRoute,
          useValue: {
            paramMap: of(convertToParamMap({ slug: 'spring-security' })),
            snapshot: { paramMap: convertToParamMap({ slug: 'spring-security' }) },
          },
        },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(CategoryTopicsComponent);
    fixture.detectChanges();
  });

  it('loads the category and its first page of topics', () => {
    const element: HTMLElement = fixture.nativeElement;

    expect(content.getCategory).toHaveBeenCalledWith('spring-security');
    expect(content.getTopics).toHaveBeenCalledWith({
      category: 'spring-security',
      page: 0,
      size: 6,
    } as TopicQuery);

    expect(element.querySelector('h1')?.textContent).toContain('Spring Security');
    expect(element.textContent).toContain('Filter chain, authentication, authorization, CORS and CSRF.');
    const cards = Array.from(element.querySelectorAll('a.card'));
    expect(cards.length).toBe(2);
    expect(cards[0].getAttribute('href')).toBe('/topics/spring-security-filter-chain');
    expect(cards[0].textContent).toContain('Spring Security Filter Chain');
    expect(cards[0].textContent).toContain('Medium');
    expect(cards[0].textContent).toContain('11 min');
    expect(cards[0].textContent).toContain('2 diagrams');
    expect(cards[1].textContent).toContain('Easy');
    expect(cards[1].textContent).toContain('1 diagram');
    expect(element.textContent).toContain('Showing 1–2 of 2 topics');
  });

  it('re-queries with the selected difficulty and resets the page', () => {
    const buttons = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('[aria-label="Filter by difficulty"] button'),
    ) as HTMLButtonElement[];
    expect(buttons.map((button) => button.textContent?.trim())).toEqual([
      'All levels',
      'Easy',
      'Medium',
      'Hard',
    ]);
    expect(buttons[0].getAttribute('aria-pressed')).toBe('true');

    buttons[3].click();
    fixture.detectChanges();

    expect(content.getTopics).toHaveBeenCalledWith({
      category: 'spring-security',
      difficulty: 'HARD',
      page: 0,
      size: 6,
    } as TopicQuery);
    expect(buttons[3].getAttribute('aria-pressed')).toBe('true');
    expect(buttons[0].getAttribute('aria-pressed')).toBe('false');
  });

  it('debounces search input before querying topics', fakeAsync(() => {
    const input = (fixture.nativeElement as HTMLElement).querySelector(
      'input[type="search"]',
    ) as HTMLInputElement;
    content.getTopics.calls.reset();

    input.value = 'f';
    input.dispatchEvent(new Event('input'));
    tick(150);
    input.value = 'filter';
    input.dispatchEvent(new Event('input'));
    tick(299);
    expect(content.getTopics).not.toHaveBeenCalled();

    tick(1);
    expect(content.getTopics).toHaveBeenCalledTimes(1);
    expect(content.getTopics).toHaveBeenCalledWith({
      category: 'spring-security',
      search: 'filter',
      page: 0,
      size: 6,
    } as TopicQuery);
  }));

  it('paginates with previous and next buttons', () => {
    const firstPage = pageOf([summary(1, 'Topic one', 'topic-one')], 0, 2, 7);
    const secondPage = pageOf([summary(7, 'Topic seven', 'topic-seven')], 1, 2, 7);
    content.getTopics.and.returnValues(of(firstPage), of(secondPage));
    fixture.componentInstance.retry();
    fixture.detectChanges();

    const element: HTMLElement = fixture.nativeElement;
    const pagination = () => element.querySelector('nav[aria-label="Pagination"]') as HTMLElement;
    const buttons = () =>
      Array.from(pagination().querySelectorAll('button')) as HTMLButtonElement[];

    expect(pagination().textContent).toContain('Page 1 of 2');
    expect(buttons()[0].disabled).toBeTrue();
    expect(buttons()[1].disabled).toBeFalse();

    buttons()[1].click();
    fixture.detectChanges();

    expect(content.getTopics).toHaveBeenCalledWith({
      category: 'spring-security',
      page: 1,
      size: 6,
    } as TopicQuery);
    expect(pagination().textContent).toContain('Page 2 of 2');
    expect(buttons()[0].disabled).toBeFalse();
    expect(buttons()[1].disabled).toBeTrue();
    expect(element.textContent).toContain('Showing 7–7 of 7 topics');
  });

  it('shows an empty state and resets filters', () => {
    content.getTopics.and.returnValues(
      of(pageOf([])),
      of(pageOf([summary(1, 'Back again', 'back-again')])),
    );
    fixture.componentInstance.setDifficulty('HARD');
    fixture.detectChanges();

    const element: HTMLElement = fixture.nativeElement;
    expect(element.textContent).toContain('No topics match these filters');

    const reset = Array.from(element.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('Reset filters'),
    ) as HTMLButtonElement;
    expect(reset).toBeTruthy();
    reset.click();
    fixture.detectChanges();

    expect(content.getTopics.calls.mostRecent().args[0]).toEqual({
      category: 'spring-security',
      page: 0,
      size: 6,
    } as TopicQuery);
    expect(element.textContent).toContain('Back again');
  });

  it('shows an error state when the category or topics fail to load', () => {
    content.getCategory.and.returnValue(
      throwError(() => new HttpErrorResponse({ status: 404 })),
    );
    content.getTopics.and.returnValue(
      throwError(() => new HttpErrorResponse({ status: 404 })),
    );
    fixture.componentInstance.retry();
    fixture.detectChanges();

    const element: HTMLElement = fixture.nativeElement;
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Could not load this category',
    );

    content.getCategory.and.returnValue(of(CATEGORY));
    content.getTopics.and.returnValue(
      of(pageOf([summary(1, 'Recovered', 'recovered')])),
    );
    (element.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(element.querySelector('[role="alert"]')).toBeNull();
    expect(element.textContent).toContain('Recovered');
  });
});
