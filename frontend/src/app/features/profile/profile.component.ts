import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit } from '@angular/core';
import { tap } from 'rxjs';
import { BankingApi } from '../../core/api/banking-api.service';
import { Profile } from '../../core/api/models';
import { Session } from '../../core/auth/session.service';
import { ReadState } from '../../core/state/read-state';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { IconComponent } from '../../shared/icon.component';

@Component({
  selector: 'app-profile', imports: [DatePipe, ApiAlertComponent, IconComponent],
  templateUrl: './profile.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileComponent implements OnInit {
  private readonly api = inject(BankingApi);
  private readonly session = inject(Session);
  protected readonly profile = new ReadState<Profile>(inject(DestroyRef));
  ngOnInit(): void { this.load(); }
  protected load(): void { this.profile.load(this.api.profile().pipe(tap(profile => this.session.profile.set(profile)))); }
  protected logout(): void { this.session.clear('logout'); }
}
