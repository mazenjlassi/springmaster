import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed, fakeAsync, flushMicrotasks } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';
import { TopicDetail } from '../../core/models/content.models';
import { ContentService } from '../../core/services/content.service';
import { MermaidService } from '../../core/services/mermaid.service';
import { TopicDetailComponent } from './topic-detail.component';

const TOPIC: TopicDetail = {
  id: 11,
  title: 'Spring Security Filter Chain',
  slug: 'spring-security-filter-chain',
  category: {
    id: 5,
    name: 'Spring Security',
    slug: 'spring-security',
    icon: 'shield',
    color: '#4f46e5',
  },
  shortExplanation:
    'Every HTTP request passes through a chain of servlet filters before it reaches a controller.',
  keyConcepts: [
    'SecurityFilterChain is an ordered chain of servlet filters.',
    'Filters run before DispatcherServlet and inspect or mutate requests.',
    'Only one filter chain matches a request.',
  ],
  importantAnnotations: ['@Bean', '@EnableWebSecurity', '@Order'],
  codeExample:
    '@Bean\nSecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {\n  return http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated()).build();\n}',
  commonMistakes: [
    'Defining multiple chains without matching rules.',
    'Disabling CSRF for a browser session API.',
  ],
  difficulty: 'HARD',
  estimatedMinutes: 12,
  diagrams: [
    {
      id: 21,
      title: 'Filter chain request flow',
      description: 'How a request travels through the security filters.',
      diagramType: 'flowchart',
      mermaidCode: 'flowchart LR\n  A[Client] --> B[Security Filter Chain]\n  B --> C[DispatcherServlet]',
      displayOrder: 1,
    },
    {
      id: 22,
      title: 'Login sequence',
      description: null,
      diagramType: 'sequence',
      mermaidCode: 'sequenceDiagram\n  Client->>Server: POST /login',
      displayOrder: 2,
    },
  ],
  createdAt: '2026-01-01T10:00:00Z',
  updatedAt: '2026-02-01T10:00:00Z',
};

describe('TopicDetailComponent', () => {
  let fixture: ComponentFixture<TopicDetailComponent>;
  let content: jasmine.SpyObj<ContentService>;
  let routeParams: Subject<unknown>;
  let mermaid: jasmine.SpyObj<MermaidService>;

  beforeEach(async () => {
    routeParams = new Subject();
    content = jasmine.createSpyObj<ContentService>('ContentService', ['getTopic']);
    content.getTopic.and.returnValue(of(TOPIC));
    mermaid = jasmine.createSpyObj<MermaidService>('MermaidService', ['render']);
    mermaid.render.and.returnValue(Promise.resolve('<svg data-test="mermaid"></svg>'));

    await TestBed.configureTestingModule({
      imports: [TopicDetailComponent],
      providers: [
        provideRouter([]),
        { provide: ContentService, useValue: content },
        { provide: MermaidService, useValue: mermaid },
        {
          provide: ActivatedRoute,
          useValue: {
            paramMap: routeParams.asObservable(),
            snapshot: { paramMap: convertToParamMap({ slug: 'spring-security-filter-chain' }) },
          },
        },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(TopicDetailComponent);
    routeParams.next(convertToParamMap({ slug: 'spring-security-filter-chain' }));
  });

  it('shows a loading skeleton while the topic request is pending', () => {
    const pending = new Subject<TopicDetail>();
    content.getTopic.and.returnValue(pending.asObservable());
    fixture.componentInstance.load('spring-security-filter-chain');
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(element.querySelector('[aria-label="Loading topic"]')).not.toBeNull();
    expect(element.querySelector('h1')).toBeNull();
  });

  it('renders the revision sheet sections and diagram cards', fakeAsync(() => {
    fixture.detectChanges();
    flushMicrotasks();
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(content.getTopic).toHaveBeenCalledWith('spring-security-filter-chain');
    expect(element.querySelector('h1')?.textContent).toContain('Spring Security Filter Chain');
    expect(element.textContent).toContain('Spring Security');
    expect(element.textContent).toContain('Hard');
    expect(element.textContent).toContain('12 min');
    expect(element.textContent).toContain(
      'Every HTTP request passes through a chain of servlet filters before it reaches a controller.',
    );

    const concepts = Array.from(
      element.querySelectorAll('#key-concepts ol li'),
    ).map((item) => item.textContent?.trim());
    expect(concepts.length).toBe(3);
    expect(concepts[0]).toContain('SecurityFilterChain is an ordered chain');

    const annotations = Array.from(element.querySelectorAll('#annotations code')).map((code) =>
      code.textContent?.trim(),
    );
    expect(annotations).toEqual(['@Bean', '@EnableWebSecurity', '@Order']);

    const code = element.querySelector('#code-example pre code')?.textContent ?? '';
    expect(code).toContain('@Bean');
    expect(code).toContain('SecurityFilterChain securityFilterChain');

    expect(element.querySelectorAll('#mistakes li').length).toBe(2);
    expect(element.querySelector('#mistakes')?.textContent).toContain(
      'Disabling CSRF for a browser session API.',
    );

    const diagramCards = Array.from(element.querySelectorAll('#diagrams article'));
    expect(diagramCards.length).toBe(2);
    expect(diagramCards[0].textContent).toContain('Filter chain request flow');
    expect(diagramCards[0].textContent).toContain('Flowchart');
    expect(diagramCards[0].textContent).toContain(
      'How a request travels through the security filters.',
    );
    expect(diagramCards[1].textContent).toContain('Login sequence');
    expect(diagramCards[1].textContent).toContain('Sequence diagram');
    expect(diagramCards[0].querySelector('[data-test="mermaid"]')).not.toBeNull();
    expect(
      diagramCards[0].querySelector('a[aria-label="Open diagram in viewer"]')?.getAttribute('href'),
    ).toBe('/diagrams/21');
    expect(mermaid.render).toHaveBeenCalledWith(TOPIC.diagrams[0].mermaidCode);
    expect(mermaid.render).toHaveBeenCalledWith(TOPIC.diagrams[1].mermaidCode);
  }));

  it('shows a not-found state on 404 and does not offer retry', () => {
    content.getTopic.and.returnValue(
      throwError(() => new HttpErrorResponse({ status: 404 })),
    );
    fixture.componentInstance.load('missing-topic');
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Revision sheet not found',
    );
    expect(
      Array.from(element.querySelectorAll('[role="alert"] button')).some((button) =>
        button.textContent?.includes('Try again'),
      ),
    ).toBeFalse();
    expect(element.querySelector('[role="alert"] a')?.getAttribute('href')).toBe('/topics');
  });

  it('recovers when retrying after a server error', fakeAsync(() => {
    content.getTopic.and.returnValues(
      throwError(() => new HttpErrorResponse({ status: 503 })),
      of(TOPIC),
    );
    fixture.componentInstance.load('spring-security-filter-chain');
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Could not load this revision sheet',
    );

    (element.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    flushMicrotasks();
    fixture.detectChanges();

    expect(element.querySelector('[role="alert"]')).toBeNull();
    expect(element.querySelector('h1')?.textContent).toContain('Spring Security Filter Chain');
  }));
});
