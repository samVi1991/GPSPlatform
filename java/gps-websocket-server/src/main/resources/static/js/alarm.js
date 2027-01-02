const statusText = document.getElementById("status");
const connectButton = document.getElementById("connectButton");
const sendButton = document.getElementById("sendButton");
const messagesList = document.getElementById("messagesList");

let connection = null;

function setConnected(connected, text) {
    statusText.textContent = text;
    connectButton.disabled = connected;
    sendButton.disabled = !connected;
}

// 页面里发送的消息只有一个参数；从消息队列推送的消息有两个参数：key 和内容。
function showMessage(keyOrMessage, content) {
    const item = document.createElement("li");
    item.textContent = content === undefined ? keyOrMessage : `${keyOrMessage}: ${content}`;
    messagesList.appendChild(item);
}

document.getElementById("connectForm").addEventListener("submit", async event => {
    event.preventDefault();
    const token = document.getElementById("tokenInput").value;
    connection = new signalR.HubConnectionBuilder()
        .withUrl(`/alarmHub?access_token=${encodeURIComponent(token)}`, signalR.HttpTransportType.WebSockets)
        .build();
    connection.on("ReceiveMessage", showMessage);
    connection.onclose(error => setConnected(false, error ? `连接断开：${error.message}` : "未连接"));
    setConnected(true, "连接中");
    sendButton.disabled = true;
    try {
        await connection.start();
        setConnected(true, "已连接");
    } catch (error) {
        setConnected(false, `连接失败：${error.message}`);
    }
});

document.getElementById("sendForm").addEventListener("submit", async event => {
    event.preventDefault();
    try {
        await connection.invoke("SendMessage", document.getElementById("messageInput").value);
    } catch (error) {
        statusText.textContent = `发送失败：${error.message}`;
    }
});
