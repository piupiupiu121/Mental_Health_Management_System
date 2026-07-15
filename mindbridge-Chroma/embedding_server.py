# -*- coding: utf-8 -*-
"""
MindBridge 宓屽叆鍚戦噺鏈嶅姟
==========================
鎻愪緵涓や釜 HTTP 鎺ュ彛锛?  1. POST /embed    鈥斺€?灏嗘枃鏈浆涓哄悜閲?  2. POST /retrieve 鈥斺€?鍩轰簬鏌ヨ鍚戦噺妫€绱?Chroma 鐭ヨ瘑搴?
杩愯椤哄簭锛氬厛鍚姩鏈湇鍔★紙榛樿 0.0.0.0:5000锛夛紝鍐嶆墽琛?import_to_chroma.py
"""

import os

# 离线模式：禁止 HuggingFace Hub 联网检查（避免代理导致的启动卡顿）
os.environ["HF_HUB_OFFLINE"] = "1"
os.environ["TRANSFORMERS_OFFLINE"] = "1"

import logging
from flask import Flask, request, jsonify
from sentence_transformers import SentenceTransformer
import requests

# ============ 閰嶇疆鍖?============
EMBED_MODEL_NAME = "BAAI/bge-small-zh-v1.5"   # 宓屽叆妯″瀷鍚嶇О
SERVER_HOST = "0.0.0.0"                        # 鏈嶅姟鐩戝惉鍦板潃
SERVER_PORT = 5000                             # 鏈嶅姟绔彛
CHROMA_BASE_URL = "http://localhost:8000/api/v1"  # Chroma API 鍦板潃
COLLECTION_NAME = "psy_knowledge"              # Chroma
COLLECTION_UUID = None                         # 启动时由 ensure_collection 自动填充 闆嗗悎鍚嶇О
# ================================

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s",
)
logger = logging.getLogger("embedding_server")

# 鍔犺浇妯″瀷
logger.info("姝ｅ湪鍔犺浇宓屽叆妯″瀷: %s ...", EMBED_MODEL_NAME)
try:
    model = SentenceTransformer(EMBED_MODEL_NAME)
    logger.info("妯″瀷鍔犺浇鎴愬姛")
except Exception as e:
    logger.error("妯″瀷鍔犺浇澶辫触: %s", e)
    raise

app = Flask(__name__)


def ensure_collection():
    """确保 Chroma 集合存在（不存在则创建），并记录集合 UUID"""
    global COLLECTION_UUID
    try:
        resp = requests.get(f"{CHROMA_BASE_URL}/collections")
        if resp.status_code != 200:
            logger.error("获取集合列表失败: %s", resp.text)
            return False
        collections = resp.json()
        collection = None
        for col in collections:
            if col.get("name") == COLLECTION_NAME:
                collection = col
                break
        if collection:
            COLLECTION_UUID = collection["id"]
        else:
            create_resp = requests.post(
                f"{CHROMA_BASE_URL}/collections",
                json={"name": COLLECTION_NAME}
            )
            if create_resp.status_code != 200:
                logger.error("创建集合失败: %s", create_resp.text)
                return False
            logger.info("已创建集合: %s", COLLECTION_NAME)
            resp = requests.get(f"{CHROMA_BASE_URL}/collections")
            if resp.status_code == 200:
                for col in resp.json():
                    if col.get("name") == COLLECTION_NAME:
                        COLLECTION_UUID = col["id"]
                        break
        return True
    except Exception as e:
        logger.error("连接 Chroma 失败: %s", e)
        return False
if not ensure_collection():
    logger.warning("鏃犳硶杩炴帴鍒?Chroma锛屾绱㈠姛鑳藉彲鑳戒笉鍙敤")


@app.route("/embed", methods=["POST"])
def embed_text():
    """
    鎺ュ彛1锛氭枃鏈浆鍚戦噺
    璇锋眰浣? { "text": "寰呰浆鎹㈢殑鏂囨湰" }
    杩斿洖浣? { "embedding": [0.1, -0.2, ...] }
    """
    data = request.get_json(force=True)
    if not data or "text" not in data:
        return jsonify({"error": "璇锋眰浣撳繀椤诲寘鍚?'text' 瀛楁"}), 400

    text = data["text"]
    if not isinstance(text, str) or not text.strip():
        return jsonify({"error": "'text' 瀛楁涓嶈兘涓虹┖"}), 400

    try:
        embedding = model.encode(text).tolist()
        return jsonify({"embedding": embedding})
    except Exception as e:
        logger.error("鐢熸垚鍚戦噺澶辫触: %s", e)
        return jsonify({"error": f"鍚戦噺鐢熸垚澶辫触: {str(e)}"}), 500


@app.route("/retrieve", methods=["POST"])
def retrieve_knowledge():
    """
    鎺ュ彛2锛氭煡璇?Chroma 鐭ヨ瘑搴?    璇锋眰浣? { "query": "鏌ヨ鏂囨湰", "top_k": 3 }
    杩斿洖浣? { "documents": [...], "metadatas": [...] }
    """
    data = request.get_json(force=True)
    if not data or "query" not in data:
        return jsonify({"error": "璇锋眰浣撳繀椤诲寘鍚?'query' 瀛楁"}), 400

    query = data["query"]
    top_k = data.get("top_k", 3)

    if not isinstance(query, str) or not query.strip():
        return jsonify({"error": "'query' 瀛楁涓嶈兘涓虹┖"}), 400

    try:
        # 鐢熸垚鏌ヨ鍚戦噺
        query_embedding = model.encode(query).tolist()

        # 璋冪敤 Chroma 鏌ヨ鎺ュ彛
        payload = {
            "query_embeddings": [query_embedding],
            "n_results": top_k,
            "include": ["documents", "metadatas"]
        }
        if not COLLECTION_UUID:
            logger.error("COLLECTION_UUID 未设置，请检查 Chroma 连接")
            return jsonify({"error": "Chroma 集合未就绪，请稍后重试"}), 500
        resp = requests.post(
            f"{CHROMA_BASE_URL}/collections/{COLLECTION_UUID}/query",
            json=payload
        )
        if resp.status_code != 200:
            logger.error("Chroma 鏌ヨ澶辫触: %s", resp.text)
            return jsonify({"error": f"Chroma 鏌ヨ澶辫触: {resp.text}"}), 500

        results = resp.json()
        documents = results.get("documents", [[]])[0]
        raw_metadatas = results.get("metadatas", [[]])[0]

        # 绮剧畝鍏冩暟鎹?        metadatas = []
        for meta in raw_metadatas:
            metadatas.append({
                "title": meta.get("title", ""),
                "category": meta.get("category", ""),
            })

        return jsonify({"documents": documents, "metadatas": metadatas})

    except Exception as e:
        logger.error("妫€绱㈠け璐? %s", e)
        return jsonify({"error": f"妫€绱㈠け璐? {str(e)}"}), 500


if __name__ == "__main__":
    logger.info(
        "鍚姩 Embedding Server 浜?%s:%s锛屾ā鍨? %s",
        SERVER_HOST, SERVER_PORT, EMBED_MODEL_NAME,
    )
    app.run(host=SERVER_HOST, port=SERVER_PORT, debug=False)
