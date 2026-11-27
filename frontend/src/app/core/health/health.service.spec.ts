import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { HealthService } from './health.service';

describe('HealthService', () => {
  let service: HealthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(HealthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('accepts a ready backend', async () => {
    const result = firstValueFrom(service.checkReadiness());
    const request = http.expectOne('/actuator/health/readiness');
    expect(request.request.method).toBe('GET');
    request.flush({ status: 'UP' });
    await expect(result).resolves.toBeUndefined();
  });

  it('propagates dependency unavailability', async () => {
    const result = firstValueFrom(service.checkReadiness());
    const assertion = expect(result).rejects.toMatchObject({ status: 503 });
    http.expectOne('/actuator/health/readiness').flush({ status: 'DOWN' }, { status: 503, statusText: 'Unavailable' });
    await assertion;
  });

  it.each([null, {}, { status: 'DOWN' }, '<html>Not an API response</html>'])(
    'rejects an invalid success payload: %j',
    async (response) => {
      const result = firstValueFrom(service.checkReadiness());
      const assertion = expect(result).rejects.toThrow('Backend is not ready');
      http.expectOne('/actuator/health/readiness').flush(response);
      await assertion;
    },
  );
});
