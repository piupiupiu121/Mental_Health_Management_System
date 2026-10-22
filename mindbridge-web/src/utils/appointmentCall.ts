export type AppointmentCallMode = "voice" | "video";

export interface AppointmentCallStartDetail {
  appointmentId: number;
  mode: AppointmentCallMode;
  peerName: string;
  topic?: string;
}

const START_EVENT = "mindbridge:start-appointment-call";

export function requestAppointmentCall(detail: AppointmentCallStartDetail) {
  window.dispatchEvent(new CustomEvent<AppointmentCallStartDetail>(START_EVENT, { detail }));
}

export function onAppointmentCallRequest(handler: (detail: AppointmentCallStartDetail) => void) {
  const listener = (event: Event) => {
    const detail = (event as CustomEvent<AppointmentCallStartDetail>).detail;
    if (detail) handler(detail);
  };
  window.addEventListener(START_EVENT, listener);
  return () => window.removeEventListener(START_EVENT, listener);
}
