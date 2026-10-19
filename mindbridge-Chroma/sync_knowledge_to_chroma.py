# -*- coding: utf-8 -*-
"""
将 MySQL knowledge_base 中的 pending_sync 记录同步到 Chroma。

默认 dry-run，只检查待同步数量，不调用 Embedding 或 Chroma。

运行前需要启动：
1. Chroma: http://localhost:8000
2. Embedding 服务: http://localhost:5000

常用命令：
    python sync_knowledge_to_chroma.py
    python sync_knowledge_to_chroma.py --limit 10 --execute
    python sync_knowledge_to_chroma.py --execute
"""

from __future__ import annotations

import argparse
import os
import sys
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from typing import Any, Dict, List, Sequence, Tuple


for _stream in (sys.stdout, sys.stderr):
    if hasattr(_stream, "reconfigure"):
        _stream.reconfigure(encoding="utf-8")


MYSQL_CONFIG = {
    "host": os.getenv("MYSQL_HOST", "127.0.0.1"),
    "port": int(os.getenv("MYSQL_PORT", "3306")),
    "user": os.getenv("MYSQL_USER", "root"),
    "password": os.getenv("MYSQL_PASSWORD", "15993194998"),
    "database": os.getenv("MYSQL_DATABASE", "psy_guidance"),
    "charset": "utf8mb4",
}

EMBED_URL = os.getenv("EMBED_URL", "http://localhost:5000/embed")
CHROMA_BASE = os.getenv(
    "CHROMA_BASE",
    "http://localhost:8000/api/v2/tenants/default_tenant/databases/default_database",
)
COLLECTION_NAME = os.getenv("CHROMA_COLLECTION", "psy_knowledge")
TABLE_NAME = "knowledge_base"
VECTOR_ID_PREFIX = "kb-"
EMBEDDING_TEXT_MAX_CHARS = 2000
EMBED_RETRY_TIMES = 3
EMBED_RETRY_INTERVAL = 1.0


def get_db_connection():
    try:
        import pymysql
        from pymysql.cursors import DictCursor
    except ImportError as exc:
        raise RuntimeError("缺少 pymysql，请先执行：pip install pymysql") from exc

    config = dict(MYSQL_CONFIG)
    config["cursorclass"] = DictCursor
    config["autocommit"] = False
    return pymysql.connect(**config)


def vector_id(doc_id: int) -> str:
    return f"{VECTOR_ID_PREFIX}{doc_id}"


def build_embedding_text(title: str, content: str) -> str:
    return (title.strip() + "\n" + content.strip()).strip()[:EMBEDDING_TEXT_MAX_CHARS]


def request_json(method: str, url: str, **kwargs) -> Any:
    try:
        import requests
    except ImportError as exc:
        raise RuntimeError("缺少 requests，请先执行：pip install requests") from exc

    timeout = kwargs.pop("timeout", 20)
    client = kwargs.pop("session", requests)
    try:
        response = client.request(method, url, timeout=timeout, **kwargs)
    except requests.RequestException as exc:
        raise RuntimeError(f"请求失败：{url}，{exc}") from exc
    if response.status_code >= 300:
        raise RuntimeError(f"HTTP {response.status_code}：{response.text[:500]}")
    try:
        return response.json()
    except ValueError:
        return None


def get_embedding(text: str) -> List[float]:
    last_error = None
    for attempt in range(1, EMBED_RETRY_TIMES + 1):
        try:
            payload = request_json("POST", EMBED_URL, json={"text": text}, timeout=60)
            embedding = payload.get("embedding") if isinstance(payload, dict) else None
            if not isinstance(embedding, list) or not embedding:
                raise RuntimeError("Embedding 服务没有返回有效的 embedding 数组")
            return embedding
        except Exception as exc:
            last_error = exc
            if attempt < EMBED_RETRY_TIMES:
                time.sleep(EMBED_RETRY_INTERVAL * attempt)
    raise RuntimeError(f"生成向量失败：{last_error}")


def get_collection(session: requests.Session) -> Dict[str, Any]:
    payload = request_json("GET", f"{CHROMA_BASE}/collections", session=session)
    collections = payload.get("data") if isinstance(payload, dict) else payload
    if not isinstance(collections, list):
        raise RuntimeError("Chroma 集合列表响应格式不正确")
    for collection in collections:
        if collection.get("name") == COLLECTION_NAME:
            return collection
    raise RuntimeError(f"Chroma 中找不到集合：{COLLECTION_NAME}")


def collection_count(session: requests.Session, collection_id: str) -> int:
    payload = request_json("GET", f"{CHROMA_BASE}/collections/{collection_id}/count", session=session)
    if isinstance(payload, int):
        return payload
    if isinstance(payload, dict) and isinstance(payload.get("count"), int):
        return payload["count"]
    raise RuntimeError("无法读取 Chroma 集合数量")


def fetch_pending(limit: int = 0) -> List[Dict[str, Any]]:
    conn = get_db_connection()
    try:
        with conn.cursor() as cursor:
            sql = f"""
                SELECT id, title, content, category, tags, source, status, embedding_id
                FROM `{TABLE_NAME}`
                WHERE status = 'pending_sync'
                  AND content IS NOT NULL
                  AND TRIM(content) <> ''
                ORDER BY id
            """
            params: List[Any] = []
            if limit > 0:
                sql += " LIMIT %s"
                params.append(limit)
            cursor.execute(sql, params)
            return list(cursor.fetchall())
    finally:
        conn.close()


def upsert_batch(session: requests.Session, collection_id: str, items: Sequence[Dict[str, Any]]) -> None:
    payload = {
        "ids": [item["vector_id"] for item in items],
        "embeddings": [item["embedding"] for item in items],
        "documents": [item["content"] for item in items],
        "metadatas": [item["metadata"] for item in items],
    }
    request_json(
        "POST",
        f"{CHROMA_BASE}/collections/{collection_id}/upsert",
        session=session,
        json=payload,
        timeout=120,
    )


def mark_synced(records: Sequence[Dict[str, Any]]) -> None:
    if not records:
        return
    conn = get_db_connection()
    try:
        with conn.cursor() as cursor:
            cursor.executemany(
                f"""
                    UPDATE `{TABLE_NAME}`
                    SET embedding_id = %s, status = 'active', update_time = NOW()
                    WHERE id = %s
                """,
                [(record["vector_id"], record["id"]) for record in records],
            )
        conn.commit()
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


def prepare_record(record: Dict[str, Any]) -> Dict[str, Any]:
    title = (record.get("title") or "").strip()
    content = (record.get("content") or "").strip()
    embedding = get_embedding(build_embedding_text(title, content))
    return {
        "id": int(record["id"]),
        "vector_id": vector_id(int(record["id"])),
        "content": content,
        "embedding": embedding,
        "metadata": {
            "doc_id": int(record["id"]),
            "title": title,
            "category": record.get("category") or "",
            "tags": record.get("tags") or "",
            "source": record.get("source") or "",
            "language": "zh",
            "status": "active",
        },
        "title": title,
    }


def run_sync(limit: int, batch_size: int, workers: int) -> Tuple[int, int, int]:
    records = fetch_pending(limit)
    if not records:
        print("没有待同步的 pending_sync 记录。")
        return 0, 0, 0

    try:
        import requests
    except ImportError as exc:
        raise RuntimeError("缺少 requests，请先执行：pip install requests") from exc

    session = requests.Session()
    collection = get_collection(session)
    collection_id = collection.get("id")
    dimension = collection.get("dimension")
    if not collection_id:
        raise RuntimeError("Chroma 集合缺少 UUID")
    if not dimension:
        raise RuntimeError("Chroma 集合缺少维度信息")

    before_count = collection_count(session, collection_id)
    print(f"待同步记录：{len(records)} 条")
    print(f"目标集合：{COLLECTION_NAME} | UUID: {collection_id} | 维度: {dimension}")
    print(f"同步前向量数：{before_count}")

    synced = 0
    failed = 0

    for batch_start in range(0, len(records), batch_size):
        raw_batch = records[batch_start:batch_start + batch_size]
        prepared: List[Dict[str, Any]] = []
        with ThreadPoolExecutor(max_workers=max(1, workers)) as executor:
            futures = {executor.submit(prepare_record, record): record for record in raw_batch}
            for future in as_completed(futures):
                source_record = futures[future]
                try:
                    prepared.append(future.result())
                except Exception as exc:
                    failed += 1
                    print(f"  [失败] doc_id={source_record['id']}：{exc}")

        if prepared:
            dimensions = {len(item["embedding"]) for item in prepared}
            if dimensions != {int(dimension)}:
                raise RuntimeError(f"向量维度不匹配：服务返回 {sorted(dimensions)}，集合要求 {dimension}")
            try:
                upsert_batch(session, collection_id, prepared)
                mark_synced(prepared)
                synced += len(prepared)
                print(f"  已同步 {synced}/{len(records)} 条")
            except Exception as exc:
                failed += len(prepared)
                print(f"  [批次失败] {len(prepared)} 条：{exc}")

    after_count = collection_count(session, collection_id)
    print(f"同步后向量数：{after_count}")
    return synced, failed, len(records)


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="同步 knowledge_base 到 Chroma")
    parser.add_argument("--execute", action="store_true", help="真正调用 Embedding 并写入 Chroma")
    parser.add_argument("--limit", type=int, default=0, help="最多同步多少条，0 表示全部")
    parser.add_argument("--batch-size", type=int, default=32, help="每批写入 Chroma 的数量")
    parser.add_argument("--workers", type=int, default=4, help="并发生成向量的线程数")
    return parser.parse_args()


def main() -> int:
    args = parse_args()

    if not args.execute:
        records = fetch_pending(args.limit)
        print("========== Chroma 同步预演 ==========")
        print(f"待同步 pending_sync：{len(records)} 条")
        print(f"目标集合：{COLLECTION_NAME}")
        print(f"Embedding 服务：{EMBED_URL}")
        print(f"Chroma 服务：{CHROMA_BASE}")
        print("当前为 dry-run，没有调用 Embedding，也没有修改 Chroma 或 MySQL。")
        print("确认服务已启动后执行：python sync_knowledge_to_chroma.py --execute")
        return 0

    synced, failed, total = run_sync(
        limit=max(0, args.limit),
        batch_size=max(1, args.batch_size),
        workers=max(1, args.workers),
    )
    print("\n========== 同步结果 ==========")
    print(f"待处理：{total} 条")
    print(f"成功：{synced} 条")
    print(f"失败：{failed} 条")
    return 0 if failed == 0 else 2


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except KeyboardInterrupt:
        print("\n用户中断。已成功写入的 MySQL 状态会被保留，可重新运行继续同步。", file=sys.stderr)
        raise SystemExit(130)
    except Exception as exc:
        print(f"错误：{exc}", file=sys.stderr)
        raise SystemExit(1)