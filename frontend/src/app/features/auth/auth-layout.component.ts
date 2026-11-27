import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { IconComponent } from '../../shared/icon.component';

@Component({
  selector: 'app-auth-layout', imports: [RouterLink, IconComponent],
  templateUrl: './auth-layout.component.html',
  styles: `
    .auth-layout{display:grid;grid-template-columns:minmax(340px, .95fr) minmax(440px, 1.05fr);min-height:100dvh;background:#fff}
    .auth-story{background:#064c3c;color:#fff;padding:2.5rem 3.5rem;display:flex;flex-direction:column;position:relative;overflow:hidden}
    .auth-story::after{content:'';position:absolute;right:-210px;bottom:-280px;width:600px;height:600px;border:1px solid #ffffff12;border-radius:50%;pointer-events:none}
    .auth-story .brand{color:#fff}.auth-story .brand-symbol{background:#fff;color:#075b48}.auth-story .brand-dot{color:#a5d8be}
    .story-content{margin:auto 0;padding:4rem 0;max-width:440px}.story-eyebrow{font-size:.62rem;letter-spacing:.16em;font-weight:650;color:#afd0be;margin-bottom:1.5rem}
    .story-content h2{font-size:clamp(2.7rem,4.3vw,4.5rem);line-height:1.07;letter-spacing:-.055em;margin:0 0 1.75rem;font-weight:600}.story-content h2 span{color:#b5db94}
    .story-content>p:not(.story-eyebrow){color:#c5ded1;font-size:.95rem;max-width:360px;line-height:1.9}.story-proof{display:grid;gap:1rem;margin-top:2.5rem;font-size:.82rem;color:#e0eee6}.story-proof span{display:flex;gap:.8rem;align-items:center}
    .story-footer{font-size:.73rem;color:#afd0be;margin:0}.auth-main{padding:3rem 2rem 1.5rem;display:flex;flex-direction:column;align-items:center;justify-content:center;min-width:0}
    .auth-content{width:100%;max-width:420px;margin:auto 0;padding:1.5rem 0}.auth-main footer{text-align:center;font-size:.7rem;color:var(--color-muted);line-height:1.9;margin-top:1.5rem}.auth-main footer a{font-size:.7rem}.mobile-brand{display:none}
    @media(max-width:850px){.auth-layout{grid-template-columns:1fr}.auth-story{display:none}.auth-main{padding:2rem 1.5rem;min-height:100dvh}.mobile-brand{display:block;align-self:flex-start}.auth-content{padding:2.5rem 0;max-width:450px}}
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AuthLayoutComponent {}
