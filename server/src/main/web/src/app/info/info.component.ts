import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

@Component({
	selector: 'app-info',
	templateUrl: './info.component.html',
	styleUrls: ['./info.component.sass'],
	changeDetection: ChangeDetectionStrategy.Eager,
	standalone: false
})
export class InfoComponent {

	@Input() message?: string;

	getMessage() {
		return this.message;
	}

}
