import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { SeatUpdate } from './booking.models';

/**
 * Live seat changes for one show over a WebSocket, reconnecting automatically if the connection drops.
 * Unsubscribing closes the socket.
 */
export function seatUpdates(showId: number): Observable<SeatUpdate> {
  return new Observable<SeatUpdate>((subscriber) => {
    let socket: WebSocket | undefined;
    let retry: ReturnType<typeof setTimeout> | undefined;
    let closed = false;
    let delay = 1000;

    const connect = () => {
      socket = new WebSocket(`${environment.seatSocketUrl}?showId=${showId}`);
      socket.onopen = () => (delay = 1000);
      socket.onmessage = (event) => subscriber.next(JSON.parse(event.data) as SeatUpdate);
      socket.onclose = () => {
        if (!closed) {
          retry = setTimeout(connect, delay);
          delay = Math.min(delay * 2, 15000);
        }
      };
    };
    connect();

    return () => {
      closed = true;
      clearTimeout(retry);
      socket?.close();
    };
  });
}
