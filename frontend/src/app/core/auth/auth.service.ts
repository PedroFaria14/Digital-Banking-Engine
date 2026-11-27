import { inject, Injectable } from '@angular/core';
import { finalize, Observable, switchMap, tap } from 'rxjs';
import { BankingApi } from '../api/banking-api.service';
import { Profile } from '../api/models';
import { Session } from './session.service';
import { ApiFailure } from '../api/api-failure';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(BankingApi);
  private readonly session = inject(Session);

  login(email: string, password: string): Observable<Profile> {
    return this.api.login(email, password).pipe(switchMap(token => {
      this.session.start(token);
      let confirmed = false;
      return this.api.profile().pipe(tap(profile => {
        if (this.session.token() !== token.accessToken) throw new ApiFailure(0, null, 'A sessão mudou. Entre novamente.');
        this.session.profile.set(profile);
        confirmed = true;
      }), finalize(() => { if (!confirmed) this.session.clearIfToken(token.accessToken); }));
    }));
  }
}
