import { NgClass } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  HostListener,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DiagramCatalogItem } from '../../core/models/content.models';
import { ContentService } from '../../core/services/content.service';
import { DiagramViewComponent } from '../../shared/ui/diagram-view.component';
import { IconComponent } from '../../shared/ui/icon.component';

const TYPE_LABELS: Record<string, string> = {
  flowchart: 'Flowchart',
  sequence: 'Sequence diagram',
  er: 'ER diagram',
  state: 'State machine',
};

const TYPE_ORDER = ['flowchart', 'sequence', 'state', 'er'];

const MIN_ZOOM = 0.5;
const MAX_ZOOM = 2.5;
const ZOOM_STEP = 0.25;

interface CategoryOption {
  name: string;
  slug: string;
}

interface TypeOption {
  value: string;
  label: string;
}

interface PanStart {
  pointerId: number;
  clientX: number;
  clientY: number;
  panX: number;
  panY: number;
}

@Component({
  selector: 'app-diagram-viewer',
  standalone: true,
  imports: [NgClass, RouterLink, IconComponent, DiagramViewComponent],
  templateUrl: './diagram-viewer.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DiagramViewerComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly content = inject(ContentService);
  private readonly destroyRef = inject(DestroyRef);

  readonly diagrams = signal<DiagramCatalogItem[]>([]);
  readonly loading = signal(true);
  readonly failed = signal(false);

  readonly search = signal('');
  readonly category = signal('');
  readonly type = signal('');
  readonly selectedId = signal<number | null>(null);

  readonly zoom = signal(1);
  readonly panX = signal(0);
  readonly panY = signal(0);
  readonly dragging = signal(false);
  readonly fullscreen = signal(false);
  readonly showSource = signal(false);

  readonly categories = computed<CategoryOption[]>(() => {
    const bySlug = new Map<string, CategoryOption>();
    for (const diagram of this.diagrams()) {
      if (!bySlug.has(diagram.categorySlug)) {
        bySlug.set(diagram.categorySlug, {
          name: diagram.categoryName,
          slug: diagram.categorySlug,
        });
      }
    }
    return [...bySlug.values()].sort((a, b) => a.name.localeCompare(b.name));
  });

  readonly types = computed<TypeOption[]>(() => {
    const present = new Set(this.diagrams().map((diagram) => diagram.diagramType));
    const ordered = [...TYPE_ORDER.filter((type) => present.has(type))];
    for (const type of [...present].sort()) {
      if (!ordered.includes(type)) {
        ordered.push(type);
      }
    }
    return ordered.map((value) => ({ value, label: this.typeLabel(value) }));
  });

  readonly filtered = computed<DiagramCatalogItem[]>(() => {
    const term = this.search().trim().toLowerCase();
    const category = this.category();
    const type = this.type();
    return this.diagrams().filter((diagram) => {
      if (category && diagram.categorySlug !== category) {
        return false;
      }
      if (type && diagram.diagramType !== type) {
        return false;
      }
      if (!term) {
        return true;
      }
      const haystack = [
        diagram.title,
        diagram.description ?? '',
        diagram.topicTitle,
        diagram.categoryName,
      ];
      return haystack.some((value) => value.toLowerCase().includes(term));
    });
  });

  readonly selected = computed<DiagramCatalogItem | null>(() => {
    const list = this.filtered();
    const id = this.selectedId();
    return list.find((diagram) => diagram.id === id) ?? list[0] ?? null;
  });

  readonly selectedIndex = computed(() => {
    const current = this.selected();
    return current ? this.filtered().findIndex((diagram) => diagram.id === current.id) : -1;
  });

  readonly hasPrev = computed(() => this.selectedIndex() > 0);
  readonly hasNext = computed(() => {
    const index = this.selectedIndex();
    return index >= 0 && index < this.filtered().length - 1;
  });
  readonly hasFilters = computed(
    () => this.search().trim() !== '' || this.category() !== '' || this.type() !== '',
  );

  readonly zoomPercent = computed(() => Math.round(this.zoom() * 100));
  readonly canZoomIn = computed(() => this.zoom() < MAX_ZOOM);
  readonly canZoomOut = computed(() => this.zoom() > MIN_ZOOM);
  readonly isTransformed = computed(
    () => this.zoom() !== 1 || this.panX() !== 0 || this.panY() !== 0,
  );
  readonly viewTransform = computed(
    () => `translate(${this.panX()}px, ${this.panY()}px) scale(${this.zoom()})`,
  );

  private panStart: PanStart | null = null;

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const raw = params.get('id');
      const id = raw !== null && raw.trim() !== '' ? Number(raw) : NaN;
      this.selectedId.set(Number.isFinite(id) ? id : null);
      this.resetViewer();
    });

    effect((onCleanup) => {
      if (!this.fullscreen()) {
        return;
      }
      const previousOverflow = document.body.style.overflow;
      document.body.style.overflow = 'hidden';
      onCleanup(() => {
        document.body.style.overflow = previousOverflow;
      });
    });

    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.failed.set(false);
    this.content.getDiagrams().subscribe({
      next: (diagrams) => {
        this.diagrams.set(diagrams);
        this.loading.set(false);
      },
      error: () => {
        this.failed.set(true);
        this.loading.set(false);
      },
    });
  }

  typeLabel(type: string): string {
    return TYPE_LABELS[type] ?? type;
  }

  onSearch(event: Event): void {
    this.search.set((event.target as HTMLInputElement).value);
    this.resetTransform();
  }

  onCategoryChange(event: Event): void {
    this.category.set((event.target as HTMLSelectElement).value);
    this.resetTransform();
  }

  setType(value: string): void {
    if (this.type() === value) {
      return;
    }
    this.type.set(value);
    this.resetTransform();
  }

  clearFilters(): void {
    this.search.set('');
    this.category.set('');
    this.type.set('');
    this.resetTransform();
  }

  select(diagram: DiagramCatalogItem): void {
    if (this.selected()?.id === diagram.id && this.selectedId() === diagram.id) {
      return;
    }
    this.selectedId.set(diagram.id);
    this.resetViewer();
    void this.router.navigate(['/diagrams', diagram.id]);
  }

  goPrevious(): void {
    const list = this.filtered();
    const index = this.selectedIndex();
    if (index > 0) {
      this.select(list[index - 1]);
    }
  }

  goNext(): void {
    const list = this.filtered();
    const index = this.selectedIndex();
    if (index >= 0 && index < list.length - 1) {
      this.select(list[index + 1]);
    }
  }

  zoomIn(): void {
    this.setZoom(this.zoom() + ZOOM_STEP);
  }

  zoomOut(): void {
    this.setZoom(this.zoom() - ZOOM_STEP);
  }

  resetView(): void {
    this.resetTransform();
  }

  toggleFullscreen(): void {
    this.fullscreen.update((active) => !active);
  }

  toggleSource(): void {
    this.showSource.update((shown) => !shown);
  }

  startPan(event: PointerEvent): void {
    if (event.button !== 0 || this.zoom() <= 1) {
      return;
    }
    const target = event.currentTarget as HTMLElement | null;
    try {
      target?.setPointerCapture?.(event.pointerId);
    } catch {
      // Synthetic events and some browsers reject pointer capture; panning still works.
    }
    this.panStart = {
      pointerId: event.pointerId,
      clientX: event.clientX,
      clientY: event.clientY,
      panX: this.panX(),
      panY: this.panY(),
    };
    this.dragging.set(true);
  }

  movePan(event: PointerEvent): void {
    if (!this.panStart || event.pointerId !== this.panStart.pointerId) {
      return;
    }
    this.panX.set(this.panStart.panX + (event.clientX - this.panStart.clientX));
    this.panY.set(this.panStart.panY + (event.clientY - this.panStart.clientY));
  }

  endPan(event: PointerEvent): void {
    if (!this.panStart || event.pointerId !== this.panStart.pointerId) {
      return;
    }
    const target = event.currentTarget as HTMLElement | null;
    try {
      if (target?.hasPointerCapture?.(event.pointerId)) {
        target.releasePointerCapture(event.pointerId);
      }
    } catch {
      // Ignore capture cleanup failures.
    }
    this.panStart = null;
    this.dragging.set(false);
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.fullscreen()) {
      this.fullscreen.set(false);
    }
  }

  private setZoom(value: number): void {
    const next = Math.min(MAX_ZOOM, Math.max(MIN_ZOOM, Math.round(value * 100) / 100));
    this.zoom.set(next);
    if (next <= 1) {
      this.panX.set(0);
      this.panY.set(0);
      this.panStart = null;
      this.dragging.set(false);
    }
  }

  private resetTransform(): void {
    this.zoom.set(1);
    this.panX.set(0);
    this.panY.set(0);
    this.panStart = null;
    this.dragging.set(false);
  }

  private resetViewer(): void {
    this.resetTransform();
    this.showSource.set(false);
  }
}
