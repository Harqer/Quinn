export enum AppEvent {
  ToggleRecording = 'app:toggle-recording',
  SetPromptMode = 'app:set-prompt-mode',
  FileUpload = 'app:file-upload',
  SendMessage = 'app:send-message',
}

export const eventBus = {
  dispatch(event: AppEvent, detail?: any) {
    window.dispatchEvent(new CustomEvent(event, { detail }));
  },
  on(event: AppEvent, callback: (detail: any) => void) {
    const handler = (e: Event) => callback((e as CustomEvent).detail);
    window.addEventListener(event, handler);
    return () => window.removeEventListener(event, handler);
  }
};
