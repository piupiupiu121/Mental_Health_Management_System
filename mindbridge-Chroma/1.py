import requests

# 测试 Embedding 服务
resp = requests.post("http://localhost:5000/embed", json={"text": "最近压力大，睡不好"})
if resp.status_code == 200:
    embedding = resp.json()["embedding"]
    print("✅ Embedding 服务正常，向量维度:", len(embedding))
else:
    print("❌ Embedding 服务异常:", resp.text)

# 测试 Chroma 检索
query_payload = {
    "query_embeddings": [embedding],
    "n_results": 3
}
resp2 = requests.post(
    "http://localhost:8000/api/v1/collections/psy_knowledge/query",
    json=query_payload
)
if resp2.status_code == 200:
    results = resp2.json()
    docs = results.get("documents", [[]])[0]
    metas = results.get("metadatas", [[]])[0]
    print("✅ 检索到", len(docs), "条结果：")
    for i, (doc, meta) in enumerate(zip(docs, metas)):
        print(f"  {i+1}. {meta.get('title', '')}: {doc[:100]}...")
else:
    print("❌ Chroma 查询失败:", resp2.text)