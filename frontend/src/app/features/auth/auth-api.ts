import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { switchMap } from 'rxjs';

interface CsrfToken {
  headerName: string;
  token: string;
}

export interface AccountProfile {
  id: string;
  role: 'ADMIN' | 'MANAGER' | 'EXPERT' | 'CANDIDATE';
  username: string;
  firstName: string;
  lastName: string;
  phone: string | null;
  demographics?: { birthDate: string | null; birthPlace: string | null; gender: string | null };
}

@Injectable({ providedIn: 'root' })
export class AuthApi {
  private readonly http = inject(HttpClient);
  private readonly path = '/api/v1/auth';

  login(credentials: { username: string; password: string }) {
    return this.postWithCsrf(`${this.path}/login`, credentials).pipe(switchMap(() => this.me()));
  }

  me() {
    return this.http.get<AccountProfile>(`${this.path}/me`);
  }

  logout() {
    return this.postWithCsrf(`${this.path}/logout`, null);
  }

  postWithCsrf<T = void>(url: string, body: object | null) {
    return this.writeWithCsrf<T>('POST', url, body);
  }

  writeWithCsrf<T>(method: 'POST' | 'PATCH' | 'PUT', url: string, body: object | null) {
    return this.http.get<CsrfToken>(`${this.path}/csrf`).pipe(
      switchMap(({ headerName, token }) =>
        this.http.request<T>(method, url, {
          body,
          headers: { [headerName]: token },
        }),
      ),
    );
  }
}
