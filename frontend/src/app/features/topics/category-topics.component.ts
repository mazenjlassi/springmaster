import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import {
  Category,
  Difficulty,
  PageResponse,
  TopicQuery,
  TopicSummary,
} from '../../core/models/content.models';
import { ContentService } from '../../core/services/content.service';
import { DifficultyBadgeComponent } from '../../shared/ui/difficulty-badge.component';
import { IconComponent, toIconName } from '../../shared/ui/icon.component';

interface DifficultyOption {
  value: Difficulty | '';
  label: string;
}

@Component({
  selector: 'app-category-topics',
  standalone: true,
  imports: [RouterLink, IconComponent, DifficultyBadgeComponent],
  templateUrl: './category-topics.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CategoryTopicsComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly content = inject(ContentService);
  private readonly destroyRef = inject(DestroyRef);

  readonly pageSize = 6;
  readonly skeletons = [1, 2, 3];
  readonly difficultyOptions: DifficultyOption[] = [
    { value: '', label: 'All levels' },
    { value: 'EASY', label: 'Easy' },
    { value: 'MEDIUM', label: 'Medium' },
    { value: 'HARD', label: 'Hard' },
  ];

  readonly slug = signal('');
  readonly category = signal<Category | null>(null);
  readonly categoryLoading = signal(true);
  readonly page = signal<PageResponse<TopicSummary> | null>(null);
  readonly loading = signal(true);
  readonly failed = signal(false);
  readonly difficulty = signal<Difficulty | ''>('');
  readonly search = signal('');
  readonly searchDraft = signal('');
  readonly pageIndex = signal(0);

  readonly hasFilters = computed(() => this.difficulty() !== '' || this.search() !== '');
  readonly startIndex = computed(() => {
    const current = this.page();
    return current && current.content.length > 0 ? current.page * current.size + 1 : 0;
  });
  readonly endIndex = computed(() => {
    const current = this.page();
    return current ? current.page * current.size + current.content.length : 0;
  });

  private searchTimer: ReturnType<typeof setTimeout> | null = null;
  private topicsRequest = 0;

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.slug.set(params.get('slug') ?? '');
      this.pageIndex.set(0);
      this.difficulty.set('');
      this.search.set('');
      this.searchDraft.set('');
      this.cancelPendingSearch();
      this.loadCategory();
      this.loadTopics();
    });

    this.destroyRef.onDestroy(() => this.cancelPendingSearch());
  }

  iconFor(category: Category) {
    return toIconName(category.icon, 'book');
  }

  tint(color: string): string {
    return /^#[0-9a-fA-F]{6}$/.test(color) ? `${color}1a` : '#eef2ff';
  }

  onSearchInput(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.searchDraft.set(value);
    this.cancelPendingSearch();
    this.searchTimer = setTimeout(() => {
      this.searchTimer = null;
      this.search.set(value.trim());
      this.pageIndex.set(0);
      this.loadTopics();
    }, 300);
  }

  setDifficulty(value: Difficulty | ''): void {
    if (this.difficulty() === value) {
      return;
    }
    this.difficulty.set(value);
    this.pageIndex.set(0);
    this.loadTopics();
  }

  resetFilters(): void {
    this.cancelPendingSearch();
    this.difficulty.set('');
    this.search.set('');
    this.searchDraft.set('');
    this.pageIndex.set(0);
    this.loadTopics();
  }

  goToPage(delta: number): void {
    const current = this.page();
    if (!current) {
      return;
    }
    const next = this.pageIndex() + delta;
    if (next < 0 || next >= current.totalPages) {
      return;
    }
    this.pageIndex.set(next);
    this.loadTopics();
  }

  retry(): void {
    if (!this.category()) {
      this.loadCategory();
    }
    this.loadTopics();
  }

  private loadCategory(): void {
    const slug = this.slug();
    this.categoryLoading.set(true);
    this.category.set(null);
    if (!slug) {
      this.categoryLoading.set(false);
      this.failed.set(true);
      return;
    }
    this.content.getCategory(slug).subscribe({
      next: (category) => {
        if (this.slug() === slug) {
          this.category.set(category);
          this.categoryLoading.set(false);
        }
      },
      error: () => {
        if (this.slug() === slug) {
          this.categoryLoading.set(false);
          this.failed.set(true);
          this.loading.set(false);
        }
      },
    });
  }

  private loadTopics(): void {
    const requestId = ++this.topicsRequest;
    const query: TopicQuery = {
      category: this.slug(),
      page: this.pageIndex(),
      size: this.pageSize,
    };
    if (this.difficulty()) {
      query.difficulty = this.difficulty() as Difficulty;
    }
    if (this.search()) {
      query.search = this.search();
    }

    this.loading.set(true);
    this.failed.set(false);

    this.content.getTopics(query).subscribe({
      next: (page) => {
        if (requestId !== this.topicsRequest) {
          return;
        }
        this.page.set(page);
        this.loading.set(false);
        this.failed.set(false);
      },
      error: () => {
        if (requestId !== this.topicsRequest) {
          return;
        }
        this.loading.set(false);
        this.failed.set(true);
      },
    });
  }

  private cancelPendingSearch(): void {
    if (this.searchTimer) {
      clearTimeout(this.searchTimer);
      this.searchTimer = null;
    }
  }
}
