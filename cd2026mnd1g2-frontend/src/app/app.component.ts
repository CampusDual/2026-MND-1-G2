import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ScrollResetService } from './core/scroll-reset.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent {
  constructor(private readonly scrollResetService: ScrollResetService) {
    this.scrollResetService.resetAfterRender();
  }
}
