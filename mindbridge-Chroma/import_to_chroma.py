# -*- coding: utf-8 -*-
"""
MindBridge 知识库导入工具
功能：从 MySQL 读取 status=active 的记录，调用 Embedding 服务生成向量，
      通过 Chroma HTTP API 存入向量数据库。
"""

import pymysql
import requests
import uuid
import logging

MYSQL_HOST = "localhost"
MYSQL_PORT = 3306
MYSQL_USER = "root"
MYSQL_PASSWORD = "15993194998"
MYSQL_DB = "psy_guidance"

EMBED_URL = "http://localhost:5000/embed"

CHROMA_BASE = "http://localhost:8000/api/v2/tenants/default_tenant/databases/default_database"
COLLECTION_NAME = "psy_knowledge"
COLLECTION_UUID_BK = None

logging.basicConfig(level=logging.INFO, format="%(asctime)s - %(levelname)s - %(message)s")
logger = logging.getLogger("import_to_chroma")


def get_db_connection():
    return pymysql.connect(
        host=MYSQL_HOST, port=MYSQL_PORT, user=MYSQL_USER,
        password=MYSQL_PASSWORD, database=MYSQL_DB,
        charset="utf8mb4", cursorclass=pymysql.cursors.DictCursor,
    )


def get_embedding(text):
    resp = requests.post(EMBED_URL, json={"text": text})
    if resp.status_code != 200:
        raise RuntimeError("Embedding请求失败: " + resp.text)
    return resp.json()["embedding"]


def ensure_collection():
    global COLLECTION_UUID_BK
    resp = requests.get(CHROMA_BASE + "/collections")
    if resp.status_code != 200:
        raise RuntimeError("获取集合列表失败: " + resp.text)
    for c in resp.json():
        if c["name"] == COLLECTION_NAME:
            COLLECTION_UUID_BK = c["id"]
            logger.info("集合 %s 已存在, UUID: %s", COLLECTION_NAME, COLLECTION_UUID_BK)
            return
    create_resp = requests.post(CHROMA_BASE + "/collections", json={"name": COLLECTION_NAME})
    if create_resp.status_code != 200:
        raise RuntimeError("创建集合失败: " + create_resp.text)
    logger.info("已创建集合: %s", COLLECTION_NAME)
    resp = requests.get(CHROMA_BASE + "/collections")
    if resp.status_code == 200:
        for c in resp.json():
            if c.get("name") == COLLECTION_NAME:
                COLLECTION_UUID_BK = c["id"]
                break


def add_to_chroma(doc_id, embedding, document, metadata):
    chroma_id = str(uuid.uuid4())
    metadata["doc_id"] = doc_id
    payload = {"ids": [chroma_id], "embeddings": [embedding], "documents": [document], "metadatas": [metadata]}
    resp = requests.post(CHROMA_BASE + "/collections/" + COLLECTION_UUID_BK + "/add", json=payload)
    # Chroma /add 成功返回 201，所以不能用 != 200
    if resp.status_code >= 300:
        logger.error("添加记录 %d 失败 (HTTP %d): %s", doc_id, resp.status_code, resp.text)
        return False
    return True


def main():
    logger.info("开始导入知识库数据...")
    ensure_collection()

    conn = get_db_connection()
    try:
        with conn.cursor() as cursor:
            cursor.execute("SELECT id, title, content, category, tags FROM knowledge_base WHERE status='active'")
            rows = cursor.fetchall()
    finally:
        conn.close()

    logger.info("共查询到 %d 条记录", len(rows))
    success, fail = 0, 0

    for row in rows:
        doc_id = row["id"]
        title = row["title"] or ""
        content = row["content"] or ""
        category = row["category"] or ""
        tags = row["tags"] or ""

        if not content.strip():
            logger.warning("记录 %d 内容为空，跳过", doc_id)
            continue

        try:
            embedding = get_embedding(content)
            metadata = {"title": title, "category": category, "tags": tags}
            if add_to_chroma(doc_id, embedding, content, metadata):
                success += 1
                logger.info("成功导入: %s", title)
            else:
                fail += 1
        except Exception as e:
            logger.error("导入记录 %d 失败: %s", doc_id, e)
            fail += 1

    logger.info("导入完成！成功: %d, 失败: %d", success, fail)




if __name__ == "__main__":
    main()
