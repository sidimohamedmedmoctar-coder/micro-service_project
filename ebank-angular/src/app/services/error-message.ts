import { HttpErrorResponse } from '@angular/common/http';

// Message lisible à partir d'une erreur HTTP : celui du micro-service s'il en donne un
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.error?.detail) {
      return error.error.detail;
    }
    if (typeof error.error === 'string' && error.error) {
      return error.error;
    }
    switch (error.status) {
      case 0:
        return "La gateway est inaccessible. Vérifiez qu'elle est démarrée.";
      case 401:
        return 'Votre session a expiré. Reconnectez-vous.';
      case 403:
        return "Vous n'avez pas le droit d'effectuer cette action.";
      case 503:
        return "Le service demandé n'est pas encore disponible. Réessayez dans quelques instants.";
    }
  }
  return 'Une erreur est survenue. Réessayez dans quelques instants.';
}
