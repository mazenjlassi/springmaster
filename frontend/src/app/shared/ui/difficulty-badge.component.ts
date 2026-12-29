import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Difficulty } from '../../core/models/content.models';

const DIFFICULTY_META: Record<Difficulty, { label: string; classes: string }> = {
  EASY: { label: 'Easy', classes: 'bg-emerald-50 text-emerald-700 ring-emerald-600/15' },
  MEDIUM: { label: 'Medium', classes: 'bg-amber-50 text-amber-700 ring-amber-600/20' },
  HARD: { label: 'Hard', classes: 'bg-rose-50 text-rose-700 ring-rose-600/15' },
};

@Component({
  selector: 'app-difficulty-badge',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="badge ring-1 ring-inset" [class]="meta().classes">{{ meta().label }}</span>
  `,
})
export class DifficultyBadgeComponent {
  readonly difficulty = input.required<Difficulty>();

  readonly meta = computed(() => DIFFICULTY_META[this.difficulty()]);
}
