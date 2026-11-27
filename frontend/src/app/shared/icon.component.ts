import { ChangeDetectionStrategy, Component, input } from '@angular/core';

const paths = {
  grid: 'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
  wallet: 'M4 5h14v4 M4 5a2 2 0 0 0 0 4h16v11H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2 M16 13h4v4h-4z',
  arrows: 'M3 7h17 M16 3l4 4-4 4 M21 17H4 M8 13l-4 4 4 4',
  file: 'M14 2H5v20h14V7z M14 2v6h5 M8 12h8 M8 16h8',
  bell: 'M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9 M10 21h4',
  user: 'M16 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0 M4 22v-3a8 8 0 0 1 16 0v3',
  shield: 'M12 2l8 4v6c0 5-8 10-8 10S4 17 4 12V6z M8 12l3 3 5-6',
  check: 'M5 12l4 4L19 6', plus: 'M12 4v16 M4 12h16',
  left: 'M15 5l-7 7 7 7', right: 'M9 5l7 7-7 7',
  logout: 'M10 3H3v18h7 M8 12h13 M16 7l5 5-5 5',
  eye: 'M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12 M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0',
  incoming: 'M6 18L18 6 M6 8v10h10', outgoing: 'M6 18L18 6 M8 6h10v10',
  bank: 'M3 9l9-6 9 6H3 M5 11v7 M10 11v7 M14 11v7 M19 11v7 M3 21h18',
} as const;
export type IconName = keyof typeof paths;

@Component({
  selector: 'app-icon',
  template: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path [attr.d]="paths[name()]" /></svg>',
  styles: ':host{display:inline-flex;width:1.25rem;height:1.25rem;flex-shrink:0;vertical-align:middle}svg{width:100%;height:100%}',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class IconComponent { readonly name = input<IconName>('grid'); protected readonly paths = paths; }
