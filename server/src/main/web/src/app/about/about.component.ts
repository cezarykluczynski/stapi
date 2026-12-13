import { Component, ChangeDetectionStrategy } from '@angular/core';

@Component({
	selector: 'app-about',
	templateUrl: './about.component.html',
	styleUrls: ['./about.component.sass'],
	changeDetection: ChangeDetectionStrategy.Eager,
	standalone: false
})
export class AboutComponent {
}
