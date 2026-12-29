import { ChangeDetectionStrategy, Component } from '@angular/core';
import { IconComponent, IconName } from '../../shared/ui/icon.component';

interface ModuleCard {
  title: string;
  description: string;
  icon: IconName;
  iconClass: string;
  tag: string;
}

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [IconComponent],
  templateUrl: './home.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class HomeComponent {
  readonly chips: string[] = [
    '8 categories',
    '7 question types',
    'Mermaid diagrams',
    'Timed quizzes',
    'Code challenges',
    'JWT & Security',
  ];

  readonly modules: ModuleCard[] = [
    {
      title: 'Topic summaries',
      description:
        'Concise revision sheets: key concepts, essential annotations, a practical code example and the mistakes that cost marks or bugs in production.',
      icon: 'book',
      iconClass: 'flex h-10 w-10 items-center justify-center rounded-lg bg-indigo-50 text-indigo-600',
      tag: 'Revise',
    },
    {
      title: 'Visual diagrams',
      description:
        'Real Spring flows drawn with Mermaid: IoC container, bean lifecycle, MVC request path, JPA relationships, N+1, transactions and the security filter chain.',
      icon: 'diagram',
      iconClass: 'flex h-10 w-10 items-center justify-center rounded-lg bg-sky-50 text-sky-600',
      tag: 'Visualise',
    },
    {
      title: 'Interactive quiz engine',
      description:
        'Build 5, 10 or 15 question drills across categories and difficulty levels, with timed mode, instant scoring, explanations and topic-level feedback.',
      icon: 'quiz',
      iconClass: 'flex h-10 w-10 items-center justify-center rounded-lg bg-violet-50 text-violet-600',
      tag: 'Drill',
    },
    {
      title: 'Code challenges',
      description:
        'Read real Java and Spring snippets, identify annotations, predict behavior, spot configuration mistakes and fix JPA relationship bugs.',
      icon: 'code',
      iconClass: 'flex h-10 w-10 items-center justify-center rounded-lg bg-emerald-50 text-emerald-600',
      tag: 'Analyse',
    },
    {
      title: 'Interview practice',
      description:
        'Rehearse Junior Java, Spring Boot, Spring Security, JPA and Hibernate and scenario-based backend questions, then reveal the suggested answer.',
      icon: 'mic',
      iconClass: 'flex h-10 w-10 items-center justify-center rounded-lg bg-amber-50 text-amber-600',
      tag: 'Rehearse',
    },
    {
      title: 'Progress tracking',
      description:
        'Quiz attempts, scores, completed topics, strongest and weakest categories, incorrect answers and revision history in one dashboard.',
      icon: 'chart',
      iconClass: 'flex h-10 w-10 items-center justify-center rounded-lg bg-rose-50 text-rose-600',
      tag: 'Measure',
    },
  ];
}
