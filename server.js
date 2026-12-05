// Rumble Wild Real-Time Online Multiplayer Server (WebSocket)
// Деплоится бесплатно за 1 минуту на Render.com / Railway.app / Glitch.com
const WebSocket = require('ws');
const PORT = process.env.PORT || 8080;
const wss = new WebSocket.Server({ port: PORT });

const rooms = new Map(); // roomCode -> Map<playerId, { ws, state }>

function broadcast(roomCode, data, excludeId = null) {
  const room = rooms.get(roomCode);
  if (!room) return;
  const payload = JSON.stringify(data);
  for (const [pid, client] of room.entries()) {
    if (pid !== excludeId && client.ws.readyState === WebSocket.OPEN) {
      client.ws.send(payload);
    }
  }
}

wss.on('connection', (ws) => {
  let myRoom = null;
  let myId = null;

  ws.on('message', (raw) => {
    try {
      const msg = JSON.parse(raw.toString());
      if (msg.type === 'ping') {
        ws.send(JSON.stringify({ type: 'pong', t: msg.t }));
        return;
      }
      if (msg.type === 'join') {
        myRoom = (msg.room || 'GLOBAL').toUpperCase();
        myId = msg.id || ('p_' + Math.random().toString(36).slice(2, 8));
        if (!rooms.has(myRoom)) rooms.set(myRoom, new Map());
        const room = rooms.get(myRoom);
        const team = room.size % 2;
        const slot = room.size;
        room.set(myId, {
          ws,
          state: { id: myId, name: msg.name || 'Боец', heroId: msg.heroId || 'bunny', team, slot, x: 300, y: 300, hp: 4000, gems: 0, angle: 0 }
        });
        const players = Array.from(room.values()).map(c => c.state);
        ws.send(JSON.stringify({ type: 'joined', id: myId, room: myRoom, team, slot, players }));
        broadcast(myRoom, { type: 'player_joined', player: room.get(myId).state }, myId);
        return;
      }
      if (!myRoom || !rooms.has(myRoom)) return;
      const room = rooms.get(myRoom);
      if (msg.type === 'state' && room.has(myId)) {
        Object.assign(room.get(myId).state, msg.state);
        broadcast(myRoom, { type: 'state', id: myId, state: room.get(myId).state }, myId);
      } else if (msg.type === 'fire' || msg.type === 'super' || msg.type === 'emote') {
        broadcast(myRoom, { ...msg, id: myId }, myId);
      }
    } catch (e) {}
  });

  ws.on('close', () => {
    if (myRoom && rooms.has(myRoom) && myId) {
      rooms.get(myRoom).delete(myId);
      broadcast(myRoom, { type: 'player_left', id: myId });
      if (rooms.get(myRoom).size === 0) rooms.delete(myRoom);
    }
  });
});

console.log(`Rumble Wild Online Server running on port ${PORT}`);
