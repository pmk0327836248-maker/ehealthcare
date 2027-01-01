/**
 * Thư viện WebSocket STOMP dùng chung cho eHealthCare (Thành viên 2 phụ trách — TV1 ghép vào M03, TV2 dùng tại M05a).
 * - Endpoint: /ws (SockJS fallback cho mạng LAN đa thiết bị)
 * - Kênh nhận tin: /topic/queue/{maBacSi}
 * - Tự động kết nối lại (exponential backoff) nếu Wi-Fi/LAN tạm gián đoạn.
 */
(function (global) {
    'use strict';

    let stompClient = null;
    let isConnected = false;
    let reconnectTimer = null;
    let reconnectDelayMs = 1000;
    const MAX_RECONNECT_DELAY_MS = 10000;

    // Lưu đăng ký theo maBacSi để tự đăng ký lại ngay sau khi reconnect
    const subscriptions = new Map();
    let onConnectedHandler = null;
    let onDisconnectedHandler = null;

    function createStompOverSockJs() {
        if (typeof global.SockJS === 'undefined' || typeof global.Stomp === 'undefined') {
            return null;
        }
        const socket = new global.SockJS('/ws');
        const client = global.Stomp.over(socket);
        // Tắt log frame dày đặc trong console sản xuất
        client.debug = function () {};
        return client;
    }

    function subscribeInternal(maBacSi, callback) {
        if (!isConnected || !stompClient || !maBacSi) {
            return;
        }
        const topic = '/topic/queue/' + maBacSi;
        stompClient.subscribe(topic, function (frame) {
            try {
                const payload = JSON.parse(frame.body);
                callback(payload);
            } catch (err) {
                console.warn('[EhcQueueSocket] Lỗi đọc JSON từ ' + topic, err);
            }
        });
    }

    function scheduleReconnect() {
        if (reconnectTimer) {
            return;
        }
        reconnectTimer = setTimeout(function () {
            reconnectTimer = null;
            reconnectDelayMs = Math.min(reconnectDelayMs * 1.5, MAX_RECONNECT_DELAY_MS);
            connect(onConnectedHandler, onDisconnectedHandler);
        }, reconnectDelayMs);
    }

    function connect(onConnected, onDisconnected) {
        onConnectedHandler = onConnected || onConnectedHandler;
        onDisconnectedHandler = onDisconnected || onDisconnectedHandler;

        const client = createStompOverSockJs();
        if (!client) {
            console.warn('[EhcQueueSocket] SockJS hoặc Stomp chưa được nạp.');
            if (typeof onDisconnectedHandler === 'function') {
                onDisconnectedHandler();
            }
            return;
        }

        stompClient = client;
        stompClient.connect(
            {},
            function () {
                isConnected = true;
                reconnectDelayMs = 1000;

                // Đăng ký lại tất cả các bác sĩ đã theo dõi trước đó
                subscriptions.forEach(function (callbacks, maBacSi) {
                    callbacks.forEach(function (cb) {
                        subscribeInternal(maBacSi, cb);
                    });
                });

                if (typeof onConnectedHandler === 'function') {
                    onConnectedHandler();
                }
            },
            function () {
                isConnected = false;
                if (typeof onDisconnectedHandler === 'function') {
                    onDisconnectedHandler();
                }
                scheduleReconnect();
            }
        );
    }

    function subscribeDoctor(maBacSi, callback) {
        if (!maBacSi || typeof callback !== 'function') {
            return;
        }
        if (!subscriptions.has(maBacSi)) {
            subscriptions.set(maBacSi, []);
        }
        subscriptions.get(maBacSi).push(callback);
        if (isConnected) {
            subscribeInternal(maBacSi, callback);
        }
    }

    function subscribeDoctors(maBacSiList, callback) {
        if (!Array.isArray(maBacSiList)) {
            return;
        }
        maBacSiList.forEach(function (id) {
            subscribeDoctor(id, callback);
        });
    }

    function disconnect() {
        if (reconnectTimer) {
            clearTimeout(reconnectTimer);
            reconnectTimer = null;
        }
        if (stompClient && isConnected) {
            stompClient.disconnect(function () {
                isConnected = false;
            });
        }
        subscriptions.clear();
    }

    global.EhcQueueSocket = {
        connect: connect,
        subscribeDoctor: subscribeDoctor,
        subscribeDoctors: subscribeDoctors,
        disconnect: disconnect
    };
})(window);
