import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { Pagination } from '../core/api/models';
import { formatCount } from '../core/money/money';
import { IconComponent } from './icon.component';

@Component({
  selector: 'app-pagination', imports: [IconComponent],
  templateUrl: './pagination.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PaginationComponent {
  readonly value = input<Pagination | null>(null);
  readonly busy = input(false);
  readonly changed = output<number>();
  protected readonly count = formatCount;
  protected hasNext(value: Pagination): boolean { return value.page < 10000 && BigInt(value.page + 1) < BigInt(value.totalPages); }
}
