import { CanDeactivateFn } from '@angular/router';

export const pendingOperationGuard: CanDeactivateFn<{ canLeave(): boolean }> = component => component.canLeave();
