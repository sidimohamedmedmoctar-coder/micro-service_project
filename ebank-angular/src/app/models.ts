export type CreditStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED';

export interface CreditRequest {
  reference: string;
  customerName: string;
  customerUsername: string;
  customerId: number | null;
  amount: number;
  durationMonths: number;
  channel: 'ANGULAR' | 'TELEGRAM';
  status: CreditStatus;
  statusLabel: string;
  createdAt: string;
  decidedAt: string | null;
  decidedBy: string | null;
  decisionReason: string | null;
}

export interface CreditStats {
  total: number;
  pending: number;
  accepted: number;
  rejected: number;
  averageDecisionSeconds: number | null;
  byChannel: Record<string, number>;
}

export interface Period {
  from: string;
  to: string;
}

export interface Customer {
  id: number;
  name: string;
  email: string;
}

export interface BankAccount {
  id: string;
  date: string;
  balance: number;
  type: string;
  customerId: number;
}

export type OperationType = 'DEBIT' | 'CREDIT';

export interface AccountOperation {
  id: string;
  date: string;
  type: OperationType;
  amount: number;
  balanceAfter: number;
  description: string | null;
}

export interface OperationStats {
  customerId: number;
  operations: number;
  debits: number;
  credits: number;
  debitTotal: number;
  creditTotal: number;
}

export interface TimelinePoint {
  start: string;
  debitTotal: number;
  creditTotal: number;
  operations: number;
}

export interface OperationsSnapshot {
  minutes: number;
  ready: boolean;
  total: OperationStats;
  accounts: { accountId: string; stats: OperationStats }[];
  timeline: TimelinePoint[];
}

export interface TelegramCode {
  code: string;
  expiresAt: string;
}

export interface TelegramStatus {
  linked: boolean;
  linkedAt: string | null;
}
