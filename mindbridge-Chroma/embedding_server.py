# -*- coding: utf-8 -*-
"""
MindBridge 嵌入向量服务
==========================
提供两个 HTTP 接口：
  1. POST /embed    —— 将文本转为向量
  2. POST /retrieve —— 基于查询向量检索 Chroma 知识库

运行顺序：先启动 Chroma（chroma run --host 0.0.0.0 --port 8000），再启动本服务（默认 0.0.0.0:5000），
最后执行 import_to_chroma.py 导入知识库数据。
"""

import os
os.environ["HF_ENDPOINT"] = "https://hf-mirror.com"

import logging
import time
from flask import Flask, request, jsonify
from sentence_transformers import SentenceTransformer
import requests

# ============ 配置区 ============
MODEL_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "models", "bge-small-zh-v1.5")
EMBED_MODEL_NAME = MODEL_DIR
SERVER_HOST = "0.0.0.0"
SERVER_PORT = 5000

# Chroma v2 服务地址（heartbeat 使用根地址，集合接口使用 /api/v2）
CHROMA_RAW_URL = "http://localhost:8000"
CHROMA_BASE_URL = "http://localhost:8000/api/v2"

COLLECTION_NAME = "psy_knowledge"
COLLECTION_UUID = None

# Chroma v2 默认租户/数据库名（注意：不是 "default"，而是 "default_tenant"/"default_database"）
CHROMA_TENANT = "default_tenant"
CHROMA_DATABASE = "default_database"

# 部分版本要求创建集合请求体携带 database 字段（兼容用户约定）
CHROMA_CREATE_DATABASE_FIELD = "default"

# 获取集合列表失败时的重试次数与间隔（秒）
CHROMA_RETRY_TIMES = 3
CHROMA_RETRY_INTERVAL = 2

# Chroma 是否就绪（启动时检测，未就绪则服务继续运行但 /retrieve 返回明确错误）
CHROMA_READY = False
# ================================

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s",
)
logger = logging.getLogger("embedding_server")

logger.info("正在加载嵌入模型: %s ...", EMBED_MODEL_NAME)
try:
    model = SentenceTransformer(EMBED_MODEL_NAME)
    logger.info("模型加载成功")
except Exception as e:
    logger.error("模型加载失败: %s", e)
    raise

app = Flask(__name__)


# ============ Chroma HTTP 工具函数 ============

def _http_detail(resp, context):
    """构造包含状态码与响应体的详细错误信息（响应体为空时明确标注）"""
    try:
        body = resp.text if resp.text else "(响应体为空)"
    except Exception:
        body = "(无法读取响应体)"
    return "%s：HTTP %s，响应: %s" % (context, resp.status_code, body)


def _collections_url():
    """优先使用 Chroma v2 的 tenant/database 路径（1.5.x 实测有效），否则回退到 /api/v2/collections"""
    return "%s/tenants/%s/databases/%s/collections" % (CHROMA_BASE_URL, CHROMA_TENANT, CHROMA_DATABASE)


def _collections_url_fallback():
    return "%s/collections" % CHROMA_BASE_URL


def check_chroma_heartbeat():
    """预先检查 Chroma 服务是否已启动（GET /api/v2/heartbeat）"""
    try:
        resp = requests.get(CHROMA_RAW_URL + "/api/v2/heartbeat", timeout=5)
        if resp.status_code == 200:
            logger.info("Chroma 心跳正常: %s", resp.text)
            return True
        logger.error("Chroma 心跳异常: %s", _http_detail(resp, "心跳检查失败"))
        return False
    except requests.RequestException as e:
        logger.error("Chroma 服务未启动或无法连接: %s（请先执行: chroma run --host 0.0.0.0 --port 8000）", e)
        return False


def fetch_collections():
    """获取集合列表，失败自动重试 CHROMA_RETRY_TIMES 次，每次间隔 CHROMA_RETRY_INTERVAL 秒。

    返回 (collections 列表 或 None, 错误信息)
    兼容两种响应格式：
      - Chroma v2: {"data": [...]}
      - 部分版本: 直接返回数组 [...]
    """
    last_error = None
    urls = [_collections_url(), _collections_url_fallback()]

    for attempt in range(1, CHROMA_RETRY_TIMES + 1):
        for url in urls:
            try:
                resp = requests.get(url, timeout=5)
                if resp.status_code != 200:
                    last_error = _http_detail(resp, "获取集合列表失败")
                    logger.error("第 %s 次尝试失败 (%s): %s", attempt, url, last_error)
                    continue

                try:
                    payload = resp.json()
                except ValueError:
                    last_error = "响应不是合法 JSON，原始响应: %s" % resp.text[:500]
                    logger.error("第 %s 次尝试失败 (%s): %s", attempt, url, last_error)
                    continue

                # 兼容 {"data": [...]} 与裸数组两种格式
                if isinstance(payload, dict) and isinstance(payload.get("data"), list):
                    return payload["data"], None
                if isinstance(payload, list):
                    return payload, None

                last_error = "响应格式不符合预期（data 字段应为数组），原始响应: %s" % resp.text[:500]
                logger.error("第 %s 次尝试失败 (%s): %s", attempt, url, last_error)
                continue
            except requests.RequestException as e:
                last_error = "连接 Chroma 失败: %s" % e
                logger.error("第 %s 次尝试失败 (%s): %s", attempt, url, last_error)

        if attempt < CHROMA_RETRY_TIMES:
            logger.info("等待 %s 秒后重试...", CHROMA_RETRY_INTERVAL)
            time.sleep(CHROMA_RETRY_INTERVAL)

    return None, last_error or "获取集合列表失败"


def create_collection():
    """创建集合。请求体必须包含 {"name": ..., "database": ...}（兼容用户约定）"""
    payload = {
        "name": COLLECTION_NAME,
        "database": CHROMA_CREATE_DATABASE_FIELD,
    }
    urls = [_collections_url(), _collections_url_fallback()]
    last_error = None
    for url in urls:
        try:
            resp = requests.post(url, json=payload, timeout=10)
            if resp.status_code in (200, 201):
                logger.info("创建集合成功: %s（请求体: %s）", COLLECTION_NAME, payload)
                return True
            last_error = _http_detail(resp, "创建集合失败")
        except requests.RequestException as e:
            last_error = "创建集合请求异常: %s" % e
    logger.error("创建集合最终失败: %s", last_error)
    return False


def ensure_collection():
    """确保 Chroma 集合存在（不存在则创建），并记录集合 UUID。

    返回 True 表示 Chroma 就绪，False 表示未就绪（服务仍继续运行，/retrieve 返回明确错误）。
    """
    global COLLECTION_UUID, CHROMA_READY

    # 1. 预先检查 Chroma 服务是否启动
    if not check_chroma_heartbeat():
        logger.error("Chroma 服务未就绪，检索功能不可用（请先启动: chroma run --host 0.0.0.0 --port 8000）")
        return False

    # 2. 获取集合列表（带重试）
    collections, err = fetch_collections()
    if collections is None:
        logger.error("无法获取集合列表: %s", err)
        return False

    # 3. 查找目标集合
    collection = next((c for c in collections if c.get("name") == COLLECTION_NAME), None)

    if collection:
        COLLECTION_UUID = collection.get("id")
        logger.info("集合 %s 已存在，UUID=%s", COLLECTION_NAME, COLLECTION_UUID)
        CHROMA_READY = True
        return True

    # 4. 创建集合
    if not create_collection():
        return False

    # 5. 创建后重新获取 UUID
    collections, err = fetch_collections()
    if collections is None:
        logger.error("创建集合后重新获取列表失败: %s", err)
        return False
    for col in collections:
        if col.get("name") == COLLECTION_NAME:
            COLLECTION_UUID = col.get("id")
            break

    if not COLLECTION_UUID:
        logger.error("创建集合后仍未获取到 UUID，请检查 Chroma 响应")
        return False

    logger.info("已创建集合: %s，UUID=%s", COLLECTION_NAME, COLLECTION_UUID)
    CHROMA_READY = True
    return True


def _query_url():
    """集合查询 URL（tenant/database 路径优先）"""
    return "%s/tenants/%s/databases/%s/collections/%s/query" % (
        CHROMA_BASE_URL, CHROMA_TENANT, CHROMA_DATABASE, COLLECTION_UUID)


def _query_url_fallback():
    return "%s/collections/%s/query" % (CHROMA_BASE_URL, COLLECTION_UUID)


def chroma_not_ready_message():
    return ("Chroma 知识库未就绪（服务未启动或连接失败）。"
            "请先启动 Chroma: chroma run --host 0.0.0.0 --port 8000，然后重启本服务。")


# ============ 启动时初始化 ============
if not ensure_collection():
    logger.warning("无法连接到 Chroma，服务将继续运行，但 /retrieve 接口将返回明确错误")


# ============ HTTP 接口 ============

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
        return jsonify({"error": "向量生成失败: %s" % str(e)}), 500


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

    # Chroma 未就绪时返回明确的业务错误（503），而不是 500 崩溃
    if not CHROMA_READY or not COLLECTION_UUID:
        logger.error("COLLECTION_UUID 未设置（CHROMA_READY=%s），检索被拒绝", CHROMA_READY)
        return jsonify({"error": chroma_not_ready_message()}), 503

    try:
        query_embedding = model.encode(query).tolist()

        payload = {
            "query_embeddings": [query_embedding],
            "n_results": top_k,
            "include": ["documents", "metadatas"]
        }

        last_error = None
        for url in (_query_url(), _query_url_fallback()):
            try:
                resp = requests.post(url, json=payload, timeout=10)
                if resp.status_code != 200:
                    last_error = _http_detail(resp, "Chroma 查询失败")
                    continue
                results = resp.json()
                break
            except requests.RequestException as e:
                last_error = "Chroma 查询请求异常: %s" % e
                continue
        else:
            logger.error("Chroma 查询最终失败: %s", last_error)
            return jsonify({"error": "Chroma 查询失败: %s" % last_error}), 502

        # Chroma v2 返回 {"data": {...}}，部分版本直接返回 {...}
        data_block = results.get("data", results) if isinstance(results, dict) else results
        documents = data_block.get("documents", [[]])[0]
        raw_metadatas = data_block.get("metadatas", [[]])[0]

        metadatas = []
        for meta in raw_metadatas:
            metadatas.append({
                "title": meta.get("title", ""),
                "category": meta.get("category", ""),
            })

        return jsonify({"documents": documents, "metadatas": metadatas})

    except Exception as e:
        logger.error("检索失败: %s", e)
        return jsonify({"error": "检索失败: %s" % str(e)}), 500


if __name__ == "__main__":
    logger.info(
        "启动 Embedding Server 于 %s:%s，模型: %s，Chroma 就绪: %s",
        SERVER_HOST, SERVER_PORT, EMBED_MODEL_NAME, CHROMA_READY,
    )
    app.run(host=SERVER_HOST, port=SERVER_PORT, debug=False)
