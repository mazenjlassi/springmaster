import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { TopicDetail } from '../../core/models/content.models';
import { ContentService } from '../../core/services/content.service';
import { DiagramViewComponent } from '../../shared/ui/diagram-view.component';
import { DifficultyBadgeComponent } from '../../shared/ui/difficulty-badge.component';
import { IconComponent, toIconName } from '../../shared/ui/icon.component';

const DIAGRAM_TYPE_LABELS: Record<string, string> = {
  flowchart: 'Flowchart',
  sequence: 'Sequence diagram',
  er: 'ER diagram',
  state: 'State machine',
};

@Component({
  selector: 'app-topic-detail',
  standalone: true,
  imports: [RouterLink, DatePipe, IconComponent, DifficultyBadgeComponent, DiagramViewComponent],
  templateUrl: './topic-detail.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TopicDetailComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly content = inject(ContentService);
  private readonly destroyRef = inject(DestroyRef);

  readonly topic = signal<TopicDetail | null>(null);
  readonly loading = signal(true);
  readonly failed = signal(false);
  readonly notFound = signal(false);

  private requestSeq = 0;

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.load(params.get('slug') ?? '');
    });
  }

  load(slug: string): void {
    const requestId = ++this.requestSeq;
    this.loading.set(true);
    this.failed.set(false);
    this.notFound.set(false);
    this.topic.set(null);

    if (!slug) {
      this.loading.set(false);
      this.notFound.set(true);
      this.failed.set(true);
      return;
    }

    this.content.getTopic(slug).subscribe({
      next: (topic) => {
        if (requestId !== this.requestSeq) {
          return;
        }
        this.topic.set(topic);
        this.loading.set(false);
      },
      error: (error: HttpErrorResponse) => {
        if (requestId !== this.requestSeq) {
          return;
        }
        this.notFound.set(error.status === 404);
        this.failed.set(true);
        this.loading.set(false);
      },
    });
  }

  retry(): void {
    this.load(this.route.snapshot.paramMap.get('slug') ?? '');
  }

  iconFor(topic: TopicDetail) {
    return toIconName(topic.category.icon, 'book');
  }

  tint(color: string): string {
    return /^#[0-9a-fA-F]{6}$/.test(color) ? `${color}1a` : '#eef2ff';
  }

  diagramTypeLabel(type: string): string {
    return DIAGRAM_TYPE_LABELS[type] ?? type;
  }
}
