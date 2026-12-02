import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of } from 'rxjs';

/** How many help requests wait for a guardian: the number on the "Pedidos" tab. */
@Injectable({ providedIn: 'root' })
export class HelpBadge {
  private readonly http = inject(HttpClient);

  openCount(): Observable<number> {
    return this.http.get<{ open: number }>('/api/help-requests/open-count').pipe(
      map((count) => count.open),
      catchError(() => of(0)),
    );
  }
}
