import { Routes } from '@angular/router';
import { adminGuard, authGuard, workerGuard } from './core/auth.guard';
import { LoginComponent } from './auth/login.component';
import { ItWorksComponent } from './main/it-works.component';
import { WorkersComponent } from './main/workers.component';
import { StockComponent } from './main/stock.component';
import { AdminComponent } from './main/admin.component';
import { LaundryComponent } from './main/laundry.component';

export const routes: Routes = [
	{ path: 'login', component: LoginComponent },
	{ path: 'it-works', component: ItWorksComponent, canActivate: [authGuard, adminGuard] },
	{ path: 'workers', component: WorkersComponent, canActivate: [authGuard, workerGuard] },
	{ path: 'admin', component: AdminComponent, canActivate: [authGuard, adminGuard] },
	{ path: 'stock', component: StockComponent, canActivate: [authGuard, workerGuard] },
	{ path: 'laundry', component: LaundryComponent, canActivate: [authGuard, workerGuard] },
	{ path: '', pathMatch: 'full', redirectTo: 'login' },
	{ path: '**', redirectTo: 'login' }
];
