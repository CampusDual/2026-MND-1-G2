import { DOCUMENT } from '@angular/common';
import { afterNextRender, inject, Injectable, Injector } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs';

/**
 * Restablece el desplazamiento al cambiar de ruta o de vista local.
 */
@Injectable({ providedIn: 'root' })
export class ScrollResetService {
  private readonly document = inject(DOCUMENT);
  private readonly injector: Injector = inject(Injector);
  private readonly router = inject(Router);

  constructor() {
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd)
    ).subscribe(() => this.resetAfterRender());
  }

  resetAfterRender(): void {
    afterNextRender(() => this.resetScrollPositions(), { injector: this.injector });
  }

  private resetScrollPositions(): void {
    const windowRef = this.document.defaultView;
    windowRef?.scrollTo(0, 0);
    this.document.scrollingElement?.scrollTo(0, 0);
    this.document.documentElement.scrollTop = 0;
    if (this.document.body) {
      this.document.body.scrollTop = 0;
    }

    if (!windowRef) {
      return;
    }

    this.document.querySelectorAll<HTMLElement>('*').forEach((element) => {
      const overflowY = windowRef.getComputedStyle(element).overflowY;
      if ((overflowY === 'auto' || overflowY === 'scroll' || overflowY === 'overlay')
        && element.scrollHeight > element.clientHeight) {
        element.scrollTop = 0;
      }
    });
  }
}
