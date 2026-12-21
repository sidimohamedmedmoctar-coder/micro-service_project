import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BankService } from '../../services/bank.service';
import { errorMessage } from '../../services/error-message';

interface Message {
  author: 'user' | 'agent' | 'error';
  text: string;
}

@Component({
  selector: 'app-assistant',
  imports: [FormsModule],
  templateUrl: './assistant.html',
})
export class Assistant {
  private readonly bank = inject(BankService);
  protected readonly messages = signal<Message[]>([]);
  protected readonly waiting = signal(false);
  protected question = '';

  protected send() {
    const text = this.question.trim();
    if (!text || this.waiting()) {
      return;
    }
    this.add({ author: 'user', text });
    this.question = '';
    this.waiting.set(true);
    this.bank.ask(text).subscribe({
      next: (answer) => this.receive({ author: 'agent', text: answer }),
      error: (e) => this.receive({ author: 'error', text: errorMessage(e) }),
    });
  }

  private receive(message: Message) {
    this.add(message);
    this.waiting.set(false);
  }

  private add(message: Message) {
    this.messages.update((list) => [...list, message]);
  }
}
