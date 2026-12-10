import { Routes } from '@angular/router';
import { adminGuard, authGuard, supplierOrdersGuard, workerGuard } from './core/auth.guard';
import { LoginComponent } from './auth/login.component';
import { ItWorksComponent } from './main/it-works.component';
import { WorkersComponent } from './main/workers.component';
import { StockComponent } from './main/stock.component';
import { AdminComponent } from './main/admin.component';
import { LaundryComponent } from './main/laundry.component';
import { CabinsComponent } from './main/cabins.component';
import { MainNavigationComponent } from './layout/main-navigation.component';
import { housekeepingGuard } from './core/auth.guard';
import { SupplierOrdersComponent } from './main/supplier-orders.component';

export const routes: Routes = [
	{ path: 'login', component: LoginComponent },
	{ path: 'cliente/:token', component: ItWorksComponent },
	{ path: '', pathMatch: 'full', redirectTo: 'login' },
	{
		path: '',
		component: MainNavigationComponent,
		canActivate: [authGuard],
		children: [
			{ path: 'it-works', component: ItWorksComponent, canActivate: [adminGuard] },
			{ path: 'workers', component: WorkersComponent, canActivate: [workerGuard] },
			{ path: 'admin', component: AdminComponent, canActivate: [adminGuard] },
			{ path: 'supplier-orders', component: SupplierOrdersComponent, canActivate: [supplierOrdersGuard] },
			{ path: 'admin/cabins', component: CabinsComponent, canActivate: [adminGuard] },
			{ path: 'stock', component: StockComponent, canActivate: [workerGuard] },
			{ path: 'laundry', component: LaundryComponent, canActivate: [housekeepingGuard] }
		]
	},
	{ path: '**', redirectTo: 'login' }
];
