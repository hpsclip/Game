import http.client
import ipaddress

print("GAME MESSAGE SENDER")
print("Both phones must be connected to the same Wi-Fi network.\n")

while True:
    receiver_ip = input("Enter Game phone IP: ").strip()
    try:
        ipaddress.ip_address(receiver_ip)
        break
    except ValueError:
        print("That IP address does not look valid. Try again.\n")

while True:
    raw_port = input("Enter port [8765]: ").strip()
    if not raw_port:
        port = 8765
        break
    try:
        port = int(raw_port)
        if 1 <= port <= 65535:
            break
    except ValueError:
        pass
    print("Enter a port number from 1 to 65535.")

pairing_code = input("Enter Game pairing code: ").strip()
if not pairing_code:
    print("A pairing code is required.")
    raise SystemExit(1)

print("\nConnected details entered. Type a message and press Enter to send.")
print("Type /exit to close the sender.\n")

while True:
    message = input("You: ").strip()
    if message.lower() == "/exit":
        print("Sender closed.")
        break
    if not message:
        continue
    if len(message) > 9999:
        print("Message too long. Maximum is 9999 characters.")
        continue

    connection = None
    try:
        connection = http.client.HTTPConnection(receiver_ip, port, timeout=5)
        connection.request(
            "POST",
            "/message",
            body=message.encode("utf-8"),
            headers={
                "Content-Type": "text/plain; charset=utf-8",
                "X-Game-Token": pairing_code
            }
        )
        response = connection.getresponse()
        response_text = response.read().decode("utf-8", errors="replace")
        if response.status == 200:
            print("Sent.")
        else:
            print(f"Not sent ({response.status}): {response_text}")
    except OSError as error:
        print(f"Connection failed: {error}")
        print("Check the IP, port, pairing code, Wi-Fi, and that Game is running.")
    finally:
        if connection:
            connection.close()
