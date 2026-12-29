import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Category } from '../../core/models/content.models';
import { ContentService } from '../../core/services/content.service';
import { IconComponent, toIconName } from '../../shared/ui/icon.component';

@Component({
  selector: 'app-topics-page',
  standalone: true,
  imports: [RouterLink, IconComponent],
  templateUrl: './topics-page.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TopicsPageComponent implements OnInit {
  private readonly content = inject(ContentService);

  readonly categories = signal<Category[]>([]);
  readonly loading = signal(true);
  readonly failed = signal(false);

  readonly totalTopics = computed(() =>
    this.categories().reduce((sum, category) => sum + category.topicCount, 0),
  );

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.failed.set(false);
    this.content.getCategories().subscribe({
      next: (categories) => {
        this.categories.set(categories);
        this.loading.set(false);
      },
      error: () => {
        this.failed.set(true);
        this.loading.set(false);
      },
    });
  }

  iconFor(category: Category) {
    return toIconName(category.icon, 'book');
  }

  tint(color: string): string {
    return /^#[0-9a-fA-F]{6}$/.test(color) ? `${color}1a` : '#eef2ff';
  }
}
