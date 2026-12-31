/** Local / Docker defaults. Everything the browser talks to. */
export const environment = {
  apiUrl: 'http://localhost:8080/api', // gateway
  seatSocketUrl: 'ws://localhost:8082/ws/seats', // inventory-service live seat updates
  keycloak: {
    url: 'http://localhost:8180',
    realm: 'showtime',
    clientId: 'showtime-web',
  },
  defaultCity: 'MUM',
};
