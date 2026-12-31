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

def read_message():
    import os
    import select
    import sys
    import time
    import tty
    import termios

    fd = sys.stdin.fileno()
    previous = termios.tcgetattr(fd)
    message = ""
    print("You: ", end="", flush=True)
    try:
        tty.setraw(fd)
        while True:
            ready, _, _ = select.select([fd], [], [], None)
            if not ready:
                continue
            data = os.read(fd, 4096).decode("utf-8", errors="replace")
            if not data:
                return message

            for index, char in enumerate(data):
                if char == "\x03":
                    raise KeyboardInterrupt
                if char in ("\r", "\n"):
                    # Android keyboards may paste several lines at once.
                    # Wait briefly for the rest of a multiline paste before sending.
                    remaining = data[index + 1:]
                    if remaining:
                        message += "\n" + remaining.replace("\r\n", "\n").replace("\r", "\n")
                        sys.stdout.write("\r\n" + remaining)
                        sys.stdout.flush()
                        break
                    ready, _, _ = select.select([fd], [], [], 0.35)
                    if ready:
                        more = os.read(fd, 4096).decode("utf-8", errors="replace")
                        if more:
                            message += "\n" + more.replace("\r\n", "\n").replace("\r", "\n")
                            sys.stdout.write("\r\n" + more)
                            sys.stdout.flush()
                            break
                    sys.stdout.write("\r\n")
                    sys.stdout.flush()
                    return message
                if char in ("\x7f", "\x08"):
                    if message:
                        message = message[:-1]
                        sys.stdout.write("\b \b")
                        sys.stdout.flush()
                    continue
                if char.isprintable() or char == "\t":
                    message += char
                    sys.stdout.write(char)
                    sys.stdout.flush()
    finally:
        termios.tcsetattr(fd, termios.TCSADRAIN, previous)


while True:
    try:
        message = read_message().strip()
    except KeyboardInterrupt:
        print("\nSender closed.")
        break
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
