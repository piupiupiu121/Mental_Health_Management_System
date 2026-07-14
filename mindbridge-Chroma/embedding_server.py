# -*- coding: utf-8 -*-
"""
MindBridge 嵌入向量服务
==========================
提供两个 HTTP 接口：
  1. POST /embed    —— 将文本转为向量
  2. POST /retrieve —— 基于查询向量检索 Chroma 知识库

运行顺序：先启动本服务（默认 0.0.0.0:5000），再执行 import_to_chroma.py
"""

import os
os.environ["HF_ENDPOINT"] = "https://hf-mirror.com"

import logging
from flask import Flask, request, jsonify
from sentence_transformers import SentenceTransformer
import requests

# ============ 配置区 ============
EMBED_MODEL_NAME = "BAAI/bge-small-zh-v1.5"   # 嵌入模型名称
SERVER_HOST = "0.0.0.0"                        # 服务监听地址
SERVER_PORT = 5000                             # 服务端口
CHROMA_BASE_URL = "http://localhost:8000/api/v1"  # Chroma API 地址
COLLECTION_NAME = "psy_knowledge"              # Chroma 集合名称
# ================================

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s",
)
logger = logging.getLogger("embedding_server")

# 加载模型
logger.info("正在加载嵌入模型: %s ...", EMBED_MODEL_NAME)
try:
    model = SentenceTransformer(EMBED_MODEL_NAME)
    logger.info("模型加载成功")
except Exception as e:
    logger.error("模型加载失败: %s", e)
    raise

app = Flask(__name__)


def ensure_collection():
    """确保 Chroma 集合存在（不存在则创建）"""
    try:
        resp = requests.get(f"{CHROMA_BASE_URL}/collections")
        if resp.status_code != 200:
            logger.error("获取集合列表失败: %s", resp.text)
            return False
        collections = resp.json()
        # 检查同名集合是否存在
        exists = any(col.get("name") == COLLECTION_NAME for col in collections)
        if not exists:
            create_resp = requests.post(
                f"{CHROMA_BASE_URL}/collections",
                json={"name": COLLECTION_NAME}
            )
            if create_resp.status_code != 200:
                logger.error("创建集合失败: %s", create_resp.text)
                return False
            logger.info("已创建集合: %s", COLLECTION_NAME)
        return True
    except Exception as e:
        logger.error("连接 Chroma 失败: %s", e)
        return False


# 在启动时确保集合存在（可选）
if not ensure_collection():
    logger.warning("无法连接到 Chroma，检索功能可能不可用")


@app.route("/embed", methods=["POST"])
def embed_text():
    """
    接口1：文本转向量
    请求体: { "text": "待转换的文本" }
    返回体: { "embedding": [0.1, -0.2, ...] }
    """
    data = request.get_json(force=True)
    if not data or "text" not in data:
        return jsonify({"error": "请求体必须包含 'text' 字段"}), 400

    text = data["text"]
    if not isinstance(text, str) or not text.strip():
        return jsonify({"error": "'text' 字段不能为空"}), 400

    try:
        embedding = model.encode(text).tolist()
        return jsonify({"embedding": embedding})
    except Exception as e:
        logger.error("生成向量失败: %s", e)
        return jsonify({"error": f"向量生成失败: {str(e)}"}), 500


@app.route("/retrieve", methods=["POST"])
def retrieve_knowledge():
    """
    接口2：查询 Chroma 知识库
    请求体: { "query": "查询文本", "top_k": 3 }
    返回体: { "documents": [...], "metadatas": [...] }
    """
    data = request.get_json(force=True)
    if not data or "query" not in data:
        return jsonify({"error": "请求体必须包含 'query' 字段"}), 400

    query = data["query"]
    top_k = data.get("top_k", 3)

    if not isinstance(query, str) or not query.strip():
        return jsonify({"error": "'query' 字段不能为空"}), 400

    try:
        # 生成查询向量
        query_embedding = model.encode(query).tolist()

        # 调用 Chroma 查询接口
        payload = {
            "query_embeddings": [query_embedding],
            "n_results": top_k,
            "include": ["documents", "metadatas"]
        }
        resp = requests.post(
            f"{CHROMA_BASE_URL}/collections/{COLLECTION_NAME}/query",
            json=payload
        )
        if resp.status_code != 200:
            logger.error("Chroma 查询失败: %s", resp.text)
            return jsonify({"error": f"Chroma 查询失败: {resp.text}"}), 500

        results = resp.json()
        documents = results.get("documents", [[]])[0]
        raw_metadatas = results.get("metadatas", [[]])[0]

        # 精简元数据
        metadatas = []
        for meta in raw_metadatas:
            metadatas.append({
                "title": meta.get("title", ""),
                "category": meta.get("category", ""),
            })

        return jsonify({"documents": documents, "metadatas": metadatas})

    except Exception as e:
        logger.error("检索失败: %s", e)
        return jsonify({"error": f"检索失败: {str(e)}"}), 500


if __name__ == "__main__":
    logger.info(
        "启动 Embedding Server 于 %s:%s，模型: %s",
        SERVER_HOST, SERVER_PORT, EMBED_MODEL_NAME,
    )
    app.run(host=SERVER_HOST, port=SERVER_PORT, debug=False)