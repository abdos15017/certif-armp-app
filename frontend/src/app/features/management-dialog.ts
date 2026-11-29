import { afterNextRender, Directive, ElementRef, inject } from '@angular/core';

@Directive({ selector: 'dialog[appManagementDialog]' })
export class ManagementDialog {
  constructor() {
    const element = inject<ElementRef<HTMLDialogElement>>(ElementRef);
    afterNextRender(() => {
      if (element.nativeElement.isConnected) element.nativeElement.showModal();
    });
  }
}
