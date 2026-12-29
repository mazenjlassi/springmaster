import { Routes } from '@angular/router';
import { ShellComponent } from './shared/layout/shell.component';

export const routes: Routes = [
  {
    path: '',
    component: ShellComponent,
    children: [
      {
        path: '',
        title: 'SpringMaster — Spring Boot Revision Platform',
        loadComponent: () => import('./features/home/home.component').then((m) => m.HomeComponent),
      },
      {
        path: 'diagrams',
        title: 'Diagrams — SpringMaster',
        loadComponent: () =>
          import('./features/diagrams/diagram-viewer.component').then(
            (m) => m.DiagramViewerComponent,
          ),
      },
      {
        path: 'diagrams/:id',
        title: 'Diagram viewer — SpringMaster',
        loadComponent: () =>
          import('./features/diagrams/diagram-viewer.component').then(
            (m) => m.DiagramViewerComponent,
          ),
      },
      {
        path: 'topics',
        title: 'Topics — SpringMaster',
        loadComponent: () =>
          import('./features/topics/topics-page.component').then((m) => m.TopicsPageComponent),
      },
      {
        path: 'topics/category/:slug',
        title: 'Category — SpringMaster',
        loadComponent: () =>
          import('./features/topics/category-topics.component').then(
            (m) => m.CategoryTopicsComponent,
          ),
      },
      {
        path: 'topics/:slug',
        title: 'Revision sheet — SpringMaster',
        loadComponent: () =>
          import('./features/topics/topic-detail.component').then((m) => m.TopicDetailComponent),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
