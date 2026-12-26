import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterOutlet } from '@angular/router';
import { ApiService } from './api.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, CommonModule, FormsModule],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  private api = inject(ApiService);
  token = localStorage.getItem('lf_token');
  role = localStorage.getItem('lf_role');
  profile = JSON.parse(localStorage.getItem('lf_profile') || 'null');
  authTab = 'login';
  page = '';
  toastMessage = '';
  dashboard: any = {};
  items: any[] = [];
  reports: any[] = [];
  claims: any[] = [];
  students: any[] = [];
  search = '';
  category = '';
  reportType = 'lost';
  reportMode = 'create';
  reportId: number | null = null;
  report: any = { itemName: '', category: '', description: '', date: '', location: '', image: '' };
  loginForm: any = { email: '', password: '' };
  registerForm: any = { usn: '', name: '', email: '', phone: '', password: '' };
  adminForm: any = { username: 'admin', password: 'admin123' };

  constructor() {
    if (this.token) this.navigate(this.role === 'admin' ? 'admin-dashboard' : 'dashboard');
  }

  notify(message: string) {
    this.toastMessage = message;
    setTimeout(() => this.toastMessage = '', 3000);
  }

  saveSession(data: any) {
    this.token = data.token;
    this.role = data.role;
    this.profile = { name: data.name, id: data.id };
    localStorage.setItem('lf_token', data.token);
    localStorage.setItem('lf_role', data.role);
    localStorage.setItem('lf_profile', JSON.stringify(this.profile));
    this.navigate(this.role === 'admin' ? 'admin-dashboard' : 'dashboard');
  }

  studentLogin() {
    this.api.post('/auth/login', this.loginForm).subscribe({
      next: data => { this.saveSession(data); this.notify('Signed in successfully'); },
      error: err => this.notify(err.error?.error || 'Login failed')
    });
  }

  register() {
    this.api.post('/auth/register', this.registerForm).subscribe({
      next: () => { this.notify('Account created. Please sign in.'); this.authTab = 'login'; },
      error: err => this.notify(err.error?.error || 'Registration failed')
    });
  }

  adminLogin() {
    this.api.post('/auth/admin-login', this.adminForm).subscribe({
      next: data => { this.saveSession(data); this.notify('Admin signed in'); },
      error: err => this.notify(err.error?.error || 'Login failed')
    });
  }

  logout() {
    this.api.post('/auth/logout').subscribe({ complete: () => undefined });
    this.token = null;
    this.role = null;
    this.profile = null;
    localStorage.clear();
  }

  navigate(page: string) {
    this.page = page;
    if (page === 'dashboard' || page === 'admin-dashboard') this.loadDashboard();
    if (page === 'browse') this.loadItems();
    if (page === 'lost' || page === 'found') this.loadReports(page);
    if (page === 'claims') this.loadClaims();
    if (page === 'students') this.loadStudents();
    if (page === 'admin-lost') this.loadAdminReports('lost');
    if (page === 'admin-found') this.loadAdminReports('found');
    if (page === 'admin-claims') this.loadClaims();
  }

  loadDashboard() {
    this.api.get('/dashboard').subscribe({
      next: data => this.dashboard = data,
      error: err => this.notify(err.error?.error || 'Unable to load dashboard')
    });
  }

  loadItems() {
    const params = `?q=${encodeURIComponent(this.search)}&category=${encodeURIComponent(this.category)}`;
    this.api.get('/items' + params).subscribe({
      next: data => this.items = data,
      error: err => this.notify(err.error?.error || 'Unable to load items')
    });
  }

  loadReports(type: 'lost' | 'found') {
    this.api.get('/' + type).subscribe({
      next: data => this.reports = data,
      error: err => this.notify(err.error?.error || 'Unable to load reports')
    });
  }

  loadClaims() {
    this.api.get('/claims').subscribe({
      next: data => this.claims = data,
      error: err => this.notify(err.error?.error || 'Unable to load claims')
    });
  }

  loadStudents() {
    this.api.get('/admin/students').subscribe({
      next: data => this.students = data,
      error: err => this.notify(err.error?.error || 'Unable to load students')
    });
  }

  loadAdminReports(type: 'lost' | 'found') {
    this.api.get('/admin/' + type).subscribe({
      next: data => this.reports = data,
      error: err => this.notify(err.error?.error || 'Unable to load reports')
    });
  }

  openReport(type: 'lost' | 'found', row?: any) {
    this.reportType = type;
    this.reportMode = row ? 'edit' : 'create';
    this.reportId = row ? row[type + '_report_id'] : null;
    this.report = row ? {
      itemName: row.item_name,
      category: row.category,
      description: row.description || '',
      date: row[type + '_date'],
      location: row.location,
      image: row.photo_url || ''
    } : { itemName: '', category: '', description: '', date: '', location: '', image: '' };
  }

  saveReport() {
    const body: any = { ...this.report };
    body[this.reportType + 'Date'] = this.report.date;
    const path = '/' + this.reportType + (this.reportId ? '/' + this.reportId : '');
    const request = this.reportMode === 'edit'
      ? this.api.put(path, body)
      : this.api.post(path, body);
    request.subscribe({
      next: () => { this.notify('Report saved'); this.reportId = null; this.loadReports(this.reportType as 'lost' | 'found'); },
      error: err => this.notify(err.error?.error || 'Unable to save report')
    });
  }

  deleteReport(type: 'lost' | 'found', id: number) {
    this.api.delete(`/${type}/${id}`).subscribe({
      next: () => { this.notify('Report deleted'); this.loadReports(type); },
      error: err => this.notify(err.error?.error || 'Unable to delete report')
    });
  }

  submitClaim(id: number) {
    this.api.post('/claims', { foundReportId: id }).subscribe({
      next: () => { this.notify('Claim submitted'); this.navigate('claims'); },
      error: err => this.notify(err.error?.error || 'Unable to submit claim')
    });
  }

  setClaim(id: number, status: string) {
    this.api.put(`/claims/${id}/status`, { status }).subscribe({
      next: () => { this.notify(`Claim ${status.toLowerCase()}`); this.loadClaims(); },
      error: err => this.notify(err.error?.error || 'Unable to update claim')
    });
  }

  setReportStatus(type: 'lost' | 'found', id: number, status: string) {
    this.api.put(`/admin/${type}/${id}/status`, { status }).subscribe({
      next: () => { this.notify('Status updated'); this.loadAdminReports(type); },
      error: err => this.notify(err.error?.error || 'Unable to update status')
    });
  }

  deleteAdminReport(type: 'lost' | 'found', id: number) {
    this.api.delete(`/admin/${type}/${id}`).subscribe({
      next: () => { this.notify('Report deleted'); this.loadAdminReports(type); },
      error: err => this.notify(err.error?.error || 'Unable to delete report')
    });
  }
}
