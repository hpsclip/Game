import http.client
import getpass

ip = input("Game phone IP: ").strip()
token = getpass.getpass("Game pairing code: ").strip()

while True:
    message = input("Message (or exit): ").strip()
    if message.lower() == "exit":
        break
    if not message:
        continue
    if len(message) > 500:
        print("Maximum 500 characters.")
        continue
    try:
        conn = http.client.HTTPConnection(ip, 8765, timeout=5)
        conn.request("POST", "/message", body=message.encode("utf-8"),
                     headers={"Content-Type": "text/plain; charset=utf-8",
                              "X-Game-Token": token})
        response = conn.getresponse()
        print(response.status, response.read().decode("utf-8", errors="replace"))
        conn.close()
    except OSError as exc:
        print("Could not connect:", exc)
