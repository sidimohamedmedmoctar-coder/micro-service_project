import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../security/auth.service';

@Component({
  selector: 'app-home',
  templateUrl: './home.html',
})
export class Home {
  protected readonly auth = inject(AuthService);

  // Un utilisateur connecté arrive directement sur la première page de son espace
  constructor() {
    const router = inject(Router);
    if (this.auth.hasRole('CONSEILLER')) {
      router.navigateByUrl('/tableau-de-bord', { replaceUrl: true });
    } else if (this.auth.hasRole('CLIENT')) {
      router.navigateByUrl('/mes-demandes', { replaceUrl: true });
    }
  }
}
