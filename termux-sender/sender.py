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
    import sys
    import tty
    import termios

    fd = sys.stdin.fileno()
    previous = termios.tcgetattr(fd)
    message = ""
    paste_buffer = ""
    in_paste = False
    print("You: ", end="", flush=True)
    try:
        tty.setraw(fd)
        os.write(sys.stdout.fileno(), b"\x1b[?2004h")
        while True:
            char = os.read(fd, 1).decode("utf-8", errors="ignore")
            if not char:
                return message

            if char == "\x03":
                raise KeyboardInterrupt

            if char == "\x1b":
                sequence = os.read(fd, 5).decode("ascii", errors="ignore")
                if sequence == "[200~":
                    in_paste = True
                elif sequence == "[201~":
                    in_paste = False
                    if paste_buffer:
                        message += paste_buffer
                        sys.stdout.write(paste_buffer)
                        sys.stdout.flush()
                        paste_buffer = ""
                continue

            if in_paste:
                paste_buffer += char
                continue

            if char in ("\r", "\n"):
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
        os.write(sys.stdout.fileno(), b"\x1b[?2004l")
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
