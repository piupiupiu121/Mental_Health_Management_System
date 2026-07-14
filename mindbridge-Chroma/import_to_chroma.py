# -*- coding: utf-8 -*-
"""
MindBridge 知识库导入工具
==========================
功能：从 MySQL knowledge_base 表中读取 status='active' 的记录，
      调用本地 Embedding 服务（/embed）生成向量，
      再通过 Chroma HTTP API 存入向量数据库。

运行前提：
  1. MySQL 数据库已准备好，knowledge_base 表有数据
  2. Chroma 服务已启动（默认 localhost:8000）
  3. Embedding 服务已启动（默认 localhost:5000）
"""

import pymysql
import requests
import logging

# ============ 配置区 ============
# MySQL 配置
MYSQL_HOST = "localhost"
MYSQL_PORT = 3306
MYSQL_USER = "root"
MYSQL_PASSWORD = "15993194998"
MYSQL_DB = "psy_guidance"

# Embedding 服务
EMBED_URL = "http://localhost:5000/embed"

# Chroma API
CHROMA_BASE = "http://localhost:8000/api/v1"
COLLECTION_NAME = "psy_knowledge"
# ================================

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(message)s",
)
logger = logging.getLogger("import_to_chroma")


def get_db_connection():
    """创建 MySQL 数据库连接"""
    return pymysql.connect(
        host=MYSQL_HOST,
        port=MYSQL_PORT,
        user=MYSQL_USER,
        password=MYSQL_PASSWORD,
        database=MYSQL_DB,
        charset='utf8mb4',
        cursorclass=pymysql.cursors.DictCursor,
    )


def get_embedding(text: str):
    """调用 Embedding 服务获取向量"""
    resp = requests.post(EMBED_URL, json={"text": text})
    if resp.status_code != 200:
        raise RuntimeError(f"Embedding 请求失败: {resp.text}")
    return resp.json()["embedding"]


def ensure_collection():
    """确保 Chroma 集合存在，不存在则创建"""
    # 获取所有集合
    resp = requests.get(f"{CHROMA_BASE}/collections")
    if resp.status_code != 200:
        raise RuntimeError(f"获取集合列表失败: {resp.text}")
    collections = resp.json()
    exists = any(c["name"] == COLLECTION_NAME for c in collections)

    if not exists:
        create_resp = requests.post(
            f"{CHROMA_BASE}/collections",
            json={"name": COLLECTION_NAME}
        )
        if create_resp.status_code != 200:
            raise RuntimeError(f"创建集合失败: {create_resp.text}")
        logger.info("已创建集合: %s", COLLECTION_NAME)
    else:
        logger.info("集合 %s 已存在", COLLECTION_NAME)


def add_to_chroma(doc_id, embedding, document, metadata):
    """向 Chroma 集合添加一条记录"""
    payload = {
        "ids": [str(doc_id)],
        "embeddings": [embedding],
        "documents": [document],
        "metadatas": [metadata]
    }
    resp = requests.post(
        f"{CHROMA_BASE}/collections/{COLLECTION_NAME}/add",
        json=payload
    )
    if resp.status_code != 200:
        logger.error("添加记录 %s 失败: %s", doc_id, resp.text)
        return False
    return True


def main():
    logger.info("开始导入知识库数据...")

    # 1. 确保 Chroma 集合存在
    ensure_collection()

    # 2. 连接 MySQL 并查询活跃记录
    conn = get_db_connection()
    try:
        with conn.cursor() as cursor:
            cursor.execute("SELECT id, title, content, category, tags FROM knowledge_base WHERE status='active'")
            rows = cursor.fetchall()
    finally:
        conn.close()

    logger.info("共查询到 %d 条记录", len(rows))

    success_count = 0
    fail_count = 0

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
            # 生成向量
            embedding = get_embedding(content)

            # 组装元数据
            metadata = {
                "title": title,
                "category": category,
                "tags": tags
            }

            # 添加到 Chroma
            if add_to_chroma(doc_id, embedding, content, metadata):
                success_count += 1
                logger.info("成功导入: %s", title)
            else:
                fail_count += 1

        except Exception as e:
            logger.error("导入记录 %d 失败: %s", doc_id, e)
            fail_count += 1

    logger.info("导入完成！成功: %d, 失败: %d", success_count, fail_count)


if __name__ == "__main__":
    main()