import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);
  private base = '/api';

  headers(): HttpHeaders {
    const token = localStorage.getItem('lf_token');
    return new HttpHeaders(token ? { Authorization: `Bearer ${token}` } : {});
  }

  post(path: string, body: object = {}): Observable<any> {
    return this.http.post(`${this.base}${path}`, body, { headers: this.headers() });
  }

  get(path: string): Observable<any> {
    return this.http.get(`${this.base}${path}`, { headers: this.headers() });
  }

  put(path: string, body: object = {}): Observable<any> {
    return this.http.put(`${this.base}${path}`, body, { headers: this.headers() });
  }

  delete(path: string): Observable<any> {
    return this.http.delete(`${this.base}${path}`, { headers: this.headers() });
  }
}
