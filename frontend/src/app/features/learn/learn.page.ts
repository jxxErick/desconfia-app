import { Component } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

/** "Aprender": the way into the scam library (RF37) and the quiz (RF38). */
@Component({
  selector: 'app-learn-page',
  imports: [MatIconModule, RouterLink],
  templateUrl: './learn.page.html',
  styleUrl: './learn.page.scss',
})
export class LearnPage {}
