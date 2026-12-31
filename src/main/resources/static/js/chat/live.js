// The live connection. Reconnects by itself, waiting longer each time.

const { Client, ReconnectionTimeMode } = window.StompJs;

export function connectLive({ onUp, onDown, onEvent, beforeRetry }) {
    let wasDown = false;
    const client = new Client({
        brokerURL: `${location.protocol === "https:" ? "wss" : "ws"}://${location.host}/ws`,
        heartbeatIncoming: 20_000,
        heartbeatOutgoing: 20_000,
        reconnectDelay: 1000,
        maxReconnectDelay: 30_000,
        reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
        connectionTimeout: 20_000,
        async beforeConnect() {
            if (wasDown) {
                await beforeRetry();
            }
        },
        onConnect() {
            wasDown = false;
            client.subscribe("/user/queue/events", frame => {
                const event = JSON.parse(frame.body);
                if (event.type === "READY") {
                    onUp();
                } else {
                    onEvent(event);
                }
            });
            // Answered once events reach us. Whatever is loaded after that cannot miss a message.
            client.publish({ destination: "/app/ready", body: "{}" });
        },
        onWebSocketClose() {
            wasDown = true;
            onDown();
        },
    });
    client.activate();

    return {
        get connected() {
            return client.connected;
        },
        /** Returns false if there is no connection to send it on. */
        send(destination, body) {
            if (!client.connected) {
                return false;
            }
            client.publish({ destination: `/app/${destination}`, body: JSON.stringify(body) });
            return true;
        },
    };
}
