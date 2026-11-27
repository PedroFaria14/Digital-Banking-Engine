import { bootstrapApplication } from '@angular/platform-browser';
import { AppComponent } from './app/app.component';
import { appConfig } from './app/app.config';

bootstrapApplication(AppComponent, appConfig).catch(() => {
  // Do not log runtime configuration or future session data in the browser.
  document.body.textContent = 'Não foi possível iniciar o Finora. Recarregue a página.';
});
