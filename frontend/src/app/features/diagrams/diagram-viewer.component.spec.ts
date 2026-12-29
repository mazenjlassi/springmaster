import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, Subject, of } from 'rxjs';
import { DiagramCatalogItem } from '../../core/models/content.models';
import { ContentService } from '../../core/services/content.service';
import { MermaidService } from '../../core/services/mermaid.service';
import { DiagramViewerComponent } from './diagram-viewer.component';

const DIAGRAMS: DiagramCatalogItem[] = [
  {
    id: 101,
    topicId: 11,
    topicTitle: 'Spring Security Filter Chain',
    topicSlug: 'spring-security-filter-chain',
    categoryName: 'Spring Security',
    categorySlug: 'spring-security',
    title: 'Filter chain request flow',
    description: 'Servlet filters guarding every request.',
    diagramType: 'flowchart',
    mermaidCode: 'flowchart LR\n  A --> B',
    displayOrder: 1,
  },
  {
    id: 102,
    topicId: 12,
    topicTitle: 'Authentication Architecture',
    topicSlug: 'authentication-architecture',
    categoryName: 'Spring Security',
    categorySlug: 'spring-security',
    title: 'Authentication architecture sequence',
    description: null,
    diagramType: 'sequence',
    mermaidCode: 'sequenceDiagram\n  A->>B: authenticate',
    displayOrder: 2,
  },
  {
    id: 103,
    topicId: 21,
    topicTitle: 'Entity Relationships',
    topicSlug: 'entity-relationships',
    categoryName: 'Spring Data JPA',
    categorySlug: 'spring-data-jpa',
    title: 'Entity relationships overview',
    description: 'Owning side versus inverse side.',
    diagramType: 'er',
    mermaidCode: 'erDiagram\n  TOPIC ||--o{ CATEGORY : belongs',
    displayOrder: 3,
  },
  {
    id: 104,
    topicId: 31,
    topicTitle: 'Persistence Context and Entity States',
    topicSlug: 'persistence-context-and-entity-states',
    categoryName: 'Hibernate',
    categorySlug: 'hibernate',
    title: 'Persistence context entity states',
    description: 'Transient, managed, detached and removed states.',
    diagramType: 'state',
    mermaidCode: 'stateDiagram-v2\n  [*] --> Managed',
    displayOrder: 4,
  },
];

function catalogButtons(element: HTMLElement): HTMLButtonElement[] {
  return Array.from(
    element.querySelectorAll('[aria-label="Diagram catalog"] li button'),
  ) as HTMLButtonElement[];
}

function viewerTitle(element: HTMLElement): string {
  return (
    element
      .querySelector('section[aria-label="Diagram viewer"] h2')
      ?.textContent?.trim() ?? ''
  );
}

function buttonByText(element: HTMLElement, text: string): HTMLButtonElement {
  const match = Array.from(element.querySelectorAll('button')).find(
    (button) => button.textContent?.trim() === text,
  );
  if (!match) {
    throw new Error(`Button not found: ${text}`);
  }
  return match as HTMLButtonElement;
}

describe('DiagramViewerComponent', () => {
  let fixture: ComponentFixture<DiagramViewerComponent>;
  let content: jasmine.SpyObj<ContentService>;
  let mermaid: jasmine.SpyObj<MermaidService>;
  let routeParams: BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  let navigateSpy: jasmine.Spy;

  beforeEach(async () => {
    content = jasmine.createSpyObj<ContentService>('ContentService', ['getDiagrams']);
    content.getDiagrams.and.returnValue(of(DIAGRAMS));
    mermaid = jasmine.createSpyObj<MermaidService>('MermaidService', ['render']);
    mermaid.render.and.returnValue(Promise.resolve('<svg data-test="mermaid"></svg>'));
    routeParams = new BehaviorSubject(convertToParamMap({ id: '102' }));

    await TestBed.configureTestingModule({
      imports: [DiagramViewerComponent],
      providers: [
        provideRouter([]),
        { provide: ContentService, useValue: content },
        { provide: MermaidService, useValue: mermaid },
        { provide: ActivatedRoute, useValue: { paramMap: routeParams.asObservable() } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(DiagramViewerComponent);
    navigateSpy = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture.detectChanges();
  });

  afterEach(() => {
    document.body.style.overflow = '';
  });

  it('renders the diagram catalog and opens the route-selected diagram', async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(content.getDiagrams).toHaveBeenCalledTimes(1);
    expect(element.querySelector('h1')?.textContent).toContain('Diagrams');
    expect(element.textContent).toContain('Showing 4 of 4');
    expect(element.textContent).toContain('4 of 4 diagrams');

    const items = catalogButtons(element);
    expect(items.length).toBe(4);
    expect(items[1].getAttribute('aria-current')).toBe('true');
    expect(items[0].getAttribute('aria-current')).toBeNull();
    expect(items[2].textContent).toContain('Entity relationships overview');
    expect(items[2].textContent).toContain('Spring Data JPA');

    const viewer = element.querySelector(
      'section[aria-label="Diagram viewer"]',
    ) as HTMLElement;
    expect(viewerTitle(element)).toContain('Authentication architecture sequence');
    expect(viewer.textContent).toContain('Spring Security');
    expect(viewer.textContent).toContain('Sequence diagram');
    expect(viewer.textContent).toContain('2 / 4');
    expect(viewer.querySelector('a')?.getAttribute('href')).toBe(
      '/topics/authentication-architecture',
    );
    expect(viewer.querySelector('a')?.textContent).toContain('Authentication Architecture');
    expect(viewer.querySelector('app-diagram-view')).not.toBeNull();
    expect(viewer.querySelector('[data-test="mermaid"]')).not.toBeNull();
    expect(mermaid.render).toHaveBeenCalledWith(DIAGRAMS[1].mermaidCode);
    expect(navigateSpy).not.toHaveBeenCalled();
  });

  it('filters by search text, category and diagram type', () => {
    const element: HTMLElement = fixture.nativeElement;
    const search = element.querySelector(
      'input[aria-label="Search diagrams"]',
    ) as HTMLInputElement;

    search.value = 'filter chain';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(catalogButtons(element).length).toBe(1);
    expect(element.textContent).toContain('Showing 1 of 4');
    expect(element.textContent).toContain('1 of 4 diagrams');
    expect(viewerTitle(element)).toContain('Filter chain request flow');

    buttonByText(element, 'Clear filters').click();
    fixture.detectChanges();
    expect(catalogButtons(element).length).toBe(4);
    expect(search.value).toBe('');

    const category = element.querySelector(
      'select[aria-label="Filter by category"]',
    ) as HTMLSelectElement;
    category.value = 'spring-data-jpa';
    category.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    expect(catalogButtons(element).length).toBe(1);
    expect(catalogButtons(element)[0].textContent).toContain('Entity relationships overview');
    expect(viewerTitle(element)).toContain('Entity relationships overview');

    const typeGroup = element.querySelector(
      '[aria-label="Filter by diagram type"]',
    ) as HTMLElement;
    const typeButton = (label: string) =>
      Array.from(typeGroup.querySelectorAll('button')).find(
        (button) => button.textContent?.trim() === label,
      ) as HTMLButtonElement;

    expect(
      Array.from(typeGroup.querySelectorAll('button')).map((button) =>
        button.textContent?.trim(),
      ),
    ).toEqual([
      'All types',
      'Flowchart',
      'Sequence diagram',
      'State machine',
      'ER diagram',
    ]);

    typeButton('State machine').click();
    fixture.detectChanges();
    expect(catalogButtons(element).length).toBe(0);
    expect(element.textContent).toContain('No diagrams match these filters');
    expect(element.textContent).toContain('0 of 4 diagrams');
    expect(typeButton('State machine').getAttribute('aria-pressed')).toBe('true');

    typeButton('ER diagram').click();
    fixture.detectChanges();
    expect(catalogButtons(element).length).toBe(1);
    expect(viewerTitle(element)).toContain('Entity relationships overview');
    expect(typeButton('ER diagram').getAttribute('aria-pressed')).toBe('true');

    buttonByText(element, 'Clear filters').click();
    fixture.detectChanges();
    expect(catalogButtons(element).length).toBe(4);
    expect(category.value).toBe('');
    expect(typeButton('All types').getAttribute('aria-pressed')).toBe('true');
  });

  it('navigates with previous and next buttons within the filtered list', () => {
    const element: HTMLElement = fixture.nativeElement;
    const prev = element.querySelector(
      'button[aria-label="Previous diagram"]',
    ) as HTMLButtonElement;
    const next = element.querySelector(
      'button[aria-label="Next diagram"]',
    ) as HTMLButtonElement;

    expect(prev.disabled).toBeFalse();
    expect(next.disabled).toBeFalse();
    expect(viewerTitle(element)).toContain('Authentication architecture sequence');

    next.click();
    fixture.detectChanges();
    expect(navigateSpy).toHaveBeenCalledWith(['/diagrams', 103]);
    expect(viewerTitle(element)).toContain('Entity relationships overview');
    expect(element.textContent).toContain('3 / 4');
    expect(prev.disabled).toBeFalse();

    next.click();
    fixture.detectChanges();
    expect(navigateSpy).toHaveBeenCalledWith(['/diagrams', 104]);
    expect(viewerTitle(element)).toContain('Persistence context entity states');
    expect(element.textContent).toContain('4 / 4');
    expect(next.disabled).toBeTrue();
    expect(catalogButtons(element)[3].getAttribute('aria-current')).toBe('true');

    prev.click();
    fixture.detectChanges();
    expect(navigateSpy).toHaveBeenCalledWith(['/diagrams', 103]);
    expect(viewerTitle(element)).toContain('Entity relationships overview');
    expect(catalogButtons(element)[2].getAttribute('aria-current')).toBe('true');

    prev.click();
    fixture.detectChanges();
    expect(navigateSpy).toHaveBeenCalledWith(['/diagrams', 102]);
    prev.click();
    fixture.detectChanges();
    expect(navigateSpy).toHaveBeenCalledWith(['/diagrams', 101]);
    expect(viewerTitle(element)).toContain('Filter chain request flow');
    expect(prev.disabled).toBeTrue();
    expect(next.disabled).toBeFalse();
  });

  it('selects a diagram from the catalog list', () => {
    const element: HTMLElement = fixture.nativeElement;

    catalogButtons(element)[0].click();
    fixture.detectChanges();

    expect(navigateSpy).toHaveBeenCalledWith(['/diagrams', 101]);
    expect(viewerTitle(element)).toContain('Filter chain request flow');
    expect(viewerTitle(element)).not.toContain('Authentication');
    expect(catalogButtons(element)[0].getAttribute('aria-current')).toBe('true');
    expect(element.textContent).toContain('1 / 4');
  });

  it('follows route parameter changes and falls back to the first diagram for unknown ids', () => {
    const element: HTMLElement = fixture.nativeElement;

    routeParams.next(convertToParamMap({ id: '101' }));
    fixture.detectChanges();
    expect(viewerTitle(element)).toContain('Filter chain request flow');

    routeParams.next(convertToParamMap({ id: '9999' }));
    fixture.detectChanges();
    expect(viewerTitle(element)).toContain('Filter chain request flow');
    expect(element.textContent).toContain('1 / 4');

    routeParams.next(convertToParamMap({}));
    fixture.detectChanges();
    expect(viewerTitle(element)).toContain('Filter chain request flow');
  });

  it('zooms, pans while zoomed, clamps zoom and resets the view', () => {
    const element: HTMLElement = fixture.nativeElement;
    const viewport = element.querySelector(
      '[aria-label="Diagram viewport"]',
    ) as HTMLElement;
    const stage = viewport.firstElementChild as HTMLElement;
    const zoomValue = element.querySelector('[aria-label="Zoom level"]') as HTMLElement;
    const zoomIn = element.querySelector('button[aria-label="Zoom in"]') as HTMLButtonElement;
    const zoomOut = element.querySelector('button[aria-label="Zoom out"]') as HTMLButtonElement;
    const reset = element.querySelector(
      'button[aria-label="Reset zoom and pan"]',
    ) as HTMLButtonElement;

    expect(zoomValue.textContent?.trim()).toBe('100%');
    expect(stage.style.transform).toContain('translate(0px, 0px) scale(1)');
    expect(reset.disabled).toBeTrue();
    expect(viewport.classList.contains('cursor-grab')).toBeFalse();

    const pointer = (type: string, pointerId: number, clientX: number, clientY: number) =>
      new PointerEvent(type, { pointerId, button: 0, clientX, clientY, bubbles: true });

    viewport.dispatchEvent(pointer('pointerdown', 7, 100, 100));
    viewport.dispatchEvent(pointer('pointermove', 7, 140, 120));
    viewport.dispatchEvent(pointer('pointerup', 7, 140, 120));
    fixture.detectChanges();
    expect(stage.style.transform).toContain('translate(0px, 0px) scale(1)');

    zoomIn.click();
    fixture.detectChanges();
    expect(zoomValue.textContent?.trim()).toBe('125%');
    expect(stage.style.transform).toContain('scale(1.25)');
    expect(reset.disabled).toBeFalse();

    zoomIn.click();
    fixture.detectChanges();
    expect(zoomValue.textContent?.trim()).toBe('150%');
    expect(stage.style.transform).toContain('scale(1.5)');
    expect(viewport.textContent).toContain('Drag to pan');
    expect(viewport.classList.contains('cursor-grab')).toBeTrue();

    viewport.dispatchEvent(pointer('pointerdown', 9, 100, 100));
    viewport.dispatchEvent(pointer('pointermove', 9, 130, 125));
    fixture.detectChanges();
    expect(stage.style.transform).toContain('translate(30px, 25px) scale(1.5)');
    expect(viewport.classList.contains('cursor-grabbing')).toBeTrue();

    viewport.dispatchEvent(pointer('pointerup', 9, 130, 125));
    fixture.detectChanges();
    expect(viewport.classList.contains('cursor-grabbing')).toBeFalse();

    reset.click();
    fixture.detectChanges();
    expect(zoomValue.textContent?.trim()).toBe('100%');
    expect(stage.style.transform).toContain('translate(0px, 0px) scale(1)');
    expect(reset.disabled).toBeTrue();
    expect(viewport.textContent).not.toContain('Drag to pan');

    zoomOut.click();
    fixture.detectChanges();
    expect(zoomValue.textContent?.trim()).toBe('75%');
    zoomOut.click();
    fixture.detectChanges();
    expect(zoomValue.textContent?.trim()).toBe('50%');
    expect(zoomOut.disabled).toBeTrue();

    for (let index = 0; index < 10; index += 1) {
      zoomIn.click();
    }
    fixture.detectChanges();
    expect(zoomValue.textContent?.trim()).toBe('250%');
    expect(zoomIn.disabled).toBeTrue();
  });

  it('toggles the Mermaid source and hides it when the diagram changes', () => {
    const element: HTMLElement = fixture.nativeElement;
    const viewer = element.querySelector(
      'section[aria-label="Diagram viewer"]',
    ) as HTMLElement;
    const sourceButton = viewer.querySelector('button[aria-expanded]') as HTMLButtonElement;

    expect(sourceButton.getAttribute('aria-expanded')).toBe('false');
    expect(viewer.querySelector('pre')).toBeNull();

    sourceButton.click();
    fixture.detectChanges();
    expect(sourceButton.getAttribute('aria-expanded')).toBe('true');
    expect(viewer.querySelector('pre code')?.textContent).toContain(
      'sequenceDiagram',
    );

    (element.querySelector('button[aria-label="Next diagram"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(viewer.querySelector('pre')).toBeNull();
    expect(sourceButton.getAttribute('aria-expanded')).toBe('false');

    sourceButton.click();
    fixture.detectChanges();
    sourceButton.click();
    fixture.detectChanges();
    expect(viewer.querySelector('pre')).toBeNull();
  });

  it('enters and exits fullscreen mode with the button and Escape', () => {
    const element: HTMLElement = fixture.nativeElement;
    const root = element.firstElementChild as HTMLElement;
    const catalog = () => element.querySelector('[aria-label="Diagram catalog"]');

    expect(root.classList.contains('fixed')).toBeFalse();
    expect(catalog()).not.toBeNull();

    (element.querySelector('button[aria-label="Enter fullscreen"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(root.classList.contains('fixed')).toBeTrue();
    expect(root.classList.contains('inset-0')).toBeTrue();
    expect(root.classList.contains('z-50')).toBeTrue();
    expect(catalog()).toBeNull();
    expect(document.body.style.overflow).toBe('hidden');
    expect(element.querySelector('button[aria-label="Exit fullscreen"]')).not.toBeNull();
    expect(viewerTitle(element)).toContain('Authentication architecture sequence');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    fixture.detectChanges();
    expect(root.classList.contains('fixed')).toBeFalse();
    expect(catalog()).not.toBeNull();
    expect(document.body.style.overflow).toBe('');
    expect(element.querySelector('button[aria-label="Enter fullscreen"]')).not.toBeNull();

    (element.querySelector('button[aria-label="Enter fullscreen"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    (element.querySelector('button[aria-label="Exit fullscreen"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(root.classList.contains('fixed')).toBeFalse();
    expect(catalog()).not.toBeNull();
    expect(document.body.style.overflow).toBe('');
  });

  it('shows loading, error with retry and empty catalog states', () => {
    const element: HTMLElement = fixture.nativeElement;

    const pending = new Subject<DiagramCatalogItem[]>();
    content.getDiagrams.and.returnValue(pending.asObservable());
    fixture.componentInstance.load();
    fixture.detectChanges();
    expect(element.querySelector('[aria-label="Loading diagrams"]')).not.toBeNull();

    pending.error(new Error('network down'));
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Could not load the diagram catalog',
    );

    content.getDiagrams.and.returnValue(of(DIAGRAMS));
    (element.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')).toBeNull();
    expect(catalogButtons(element).length).toBe(4);

    content.getDiagrams.and.returnValue(of([]));
    fixture.componentInstance.load();
    fixture.detectChanges();
    expect(element.textContent).toContain('No diagrams available yet');
  });
});
