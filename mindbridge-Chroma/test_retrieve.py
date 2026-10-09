import requests

resp = requests.post(
    "http://localhost:5000/retrieve",
    json={
        "query": "去爱一个事事让着你的人，是一种不可能的期待吗？",
        "top_k": 3
    }
)

print("状态码:", resp.status_code)
print(resp.json())