import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';
import { Category } from '../../core/models/content.models';
import { ContentService } from '../../core/services/content.service';
import { TopicsPageComponent } from './topics-page.component';

const CATEGORIES: Category[] = [
  {
    id: 1,
    name: 'Spring Boot Fundamentals',
    slug: 'spring-boot-fundamentals',
    description: 'IoC container, dependency injection and auto-configuration.',
    icon: 'rocket',
    color: '#16a34a',
    displayOrder: 1,
    topicCount: 5,
  },
  {
    id: 5,
    name: 'Spring Security',
    slug: 'spring-security',
    description: 'Filter chain, authentication and authorization.',
    icon: 'shield',
    color: '#4f46e5',
    displayOrder: 5,
    topicCount: 8,
  },
];

describe('TopicsPageComponent', () => {
  let fixture: ComponentFixture<TopicsPageComponent>;
  let content: jasmine.SpyObj<ContentService>;

  beforeEach(async () => {
    content = jasmine.createSpyObj<ContentService>('ContentService', ['getCategories']);
    await TestBed.configureTestingModule({
      imports: [TopicsPageComponent],
      providers: [provideRouter([]), { provide: ContentService, useValue: content }],
    }).compileComponents();
    fixture = TestBed.createComponent(TopicsPageComponent);
  });

  it('shows a loading skeleton before categories arrive', () => {
    const pending = new Subject<Category[]>();
    content.getCategories.and.returnValue(pending.asObservable());
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(element.querySelector('[aria-label="Loading categories"]')).not.toBeNull();
    expect(element.querySelectorAll('a.card').length).toBe(0);

    pending.next(CATEGORIES);
    pending.complete();
    fixture.detectChanges();

    expect(element.querySelector('[aria-label="Loading categories"]')).toBeNull();
    expect(element.querySelectorAll('a.card').length).toBe(2);
  });

  it('renders category cards with topic counts and links', () => {
    content.getCategories.and.returnValue(of(CATEGORIES));
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(element.querySelector('h1')?.textContent).toContain('Topics');
    expect(element.textContent).toContain('13 concise revision sheets across 2 categories');
    const cards = Array.from(element.querySelectorAll('a.card'));
    expect(cards.length).toBe(2);
    expect(cards[0].getAttribute('href')).toBe('/topics/category/spring-boot-fundamentals');
    expect(cards[0].textContent).toContain('Spring Boot Fundamentals');
    expect(cards[0].textContent).toContain('5 topics');
    expect(cards[1].textContent).toContain('Spring Security');
    expect(cards[1].textContent).toContain('8 topics');
    expect(element.textContent).toContain('Open category');
  });

  it('renders an error state with retry when the API fails', () => {
    content.getCategories.and.returnValues(
      throwError(() => new HttpErrorResponse({ status: 500 })),
      of(CATEGORIES),
    );
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Could not load the categories',
    );

    (element.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(content.getCategories).toHaveBeenCalledTimes(2);
    expect(element.querySelectorAll('a.card').length).toBe(2);
  });
});
