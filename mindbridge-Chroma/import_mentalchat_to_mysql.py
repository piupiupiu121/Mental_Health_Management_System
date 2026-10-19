# -*- coding: utf-8 -*-
"""
清洗汉化后的 MentalChat16K 数据，并转换为 knowledge_base 表格式。

输入文件：
- Interview_Data_6K_zh.csv
- Synthetic_Data_10K_zh.csv

输出字段：
    title, content, category, tags, source,
    status, embedding_id, version, create_time, update_time

常用命令：
    python import_mentalchat_to_mysql.py --samples 5
    python import_mentalchat_to_mysql.py --export
    python import_mentalchat_to_mysql.py --execute

默认只预览，不连接数据库。--execute 只写 MySQL，不生成 Embedding。
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import os
import re
import sys
from datetime import datetime
from pathlib import Path
from typing import Any, Dict, Iterable, List, Tuple


for _stream in (sys.stdout, sys.stderr):
    if hasattr(_stream, "reconfigure"):
        _stream.reconfigure(encoding="utf-8")


BASE_DIR = Path(__file__).resolve().parent
EXPORT_DIR = BASE_DIR / "knowledge_base_ready_zh"
TABLE_NAME = "knowledge_base"
BATCH_SIZE = 500

DB_CONFIG = {
    "host": os.getenv("MYSQL_HOST", "127.0.0.1"),
    "port": int(os.getenv("MYSQL_PORT", "3306")),
    "user": os.getenv("MYSQL_USER", "root"),
    "password": os.getenv("MYSQL_PASSWORD", "15993194998"),
    "database": os.getenv("MYSQL_DATABASE", "psy_guidance"),
    "charset": "utf8mb4",
}

DATASETS = [
    {
        "filename": "Interview_Data_6K_zh.csv",
        "label": "Interview",
        "export_name": "Interview_Data_6K_zh.knowledge_base.csv",
        "source": "external_dataset",
        "category": "general_counseling",
        "tags": "mentalchat16k,interview,chinese,counseling",
        "priority": 2,
    },
    {
        "filename": "Synthetic_Data_10K_zh.csv",
        "label": "Synthetic",
        "export_name": "Synthetic_Data_10K_zh.knowledge_base.csv",
        "source": "external_dataset",
        "category": "general_counseling",
        "tags": "mentalchat16k,synthetic,chinese,counseling",
        "priority": 1,
    },
]

EXPORT_FIELDS = [
    "title",
    "content",
    "category",
    "tags",
    "source",
    "status",
    "embedding_id",
    "version",
    "create_time",
    "update_time",
]

MIN_QUESTION_CJK = 8
MAX_QUESTION_CJK = 1200
MIN_ANSWER_CJK = 20
MAX_ANSWER_CJK = 6000
MIN_CJK_RATIO = 0.20
TARGET_ANSWER_CJK = 400
MAX_TITLE_CHARS = 100

CJK_RE = re.compile(r"[\u3400-\u4dbf\u4e00-\u9fff]")
CONTROL_CHARS_RE = re.compile(r"[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]")
LEADING_ZH_PAREN_RE = re.compile(r"^\s*[（(][^）)]{0,600}[）)]\s*")
LEADING_ZH_BRACKET_RE = re.compile(r"^\s*[\[【](?=[^\]】]*\s)[^\]】]{0,200}[\]】]\s*")
PLACEHOLDER_NAME_RE = re.compile(r"\[(?:名(?:字|称)?|姓名)\s*(\d*)\s*\]")
UNCLOSED_PLACEHOLDER_RE = re.compile(r"^\s*\[(?:名(?:字|称)?|姓名)\s*\d*\s*[，,；;:：]?\s*")
STRAY_LEADING_RE = re.compile(r"^[\s.。…\)）\]】]+")
JUNK_TOPIC_LINE_RE = re.compile(r"^.{0,30}(?:从这开始|从这里开始|开始吧)\s*[:：]?\s*$")
JUNK_LINE_PATTERNS = [
    re.compile(r"^[\s\-—_=*#~·]{3,}$"),
    JUNK_TOPIC_LINE_RE,
]
JUNK_QUESTION_RE = re.compile(
    r"(如果你需要灵感|如果你需要启发|提示[:：]?\\s*如果需要灵感|由于响应长度限制|每个主题只提供一个示例|与每个专题有关的共同设想)",
    re.IGNORECASE,
)
SPEAKER_TAIL_RE = re.compile(r"(?:顾问|咨询师|辅导员|律师)[（(]续[）)]\s*[:：]?\s*$")


def clean_multiline(value: Any) -> str:
    if value is None:
        return ""
    text = str(value).replace("\r\n", "\n").replace("\r", "\n")
    text = CONTROL_CHARS_RE.sub("", text)
    lines: List[str] = []
    for raw_line in text.split("\n"):
        line = raw_line.strip()
        if not line:
            lines.append("")
            continue
        if any(pattern.match(line) for pattern in JUNK_LINE_PATTERNS):
            continue
        lines.append(line)
    text = "\n".join(lines)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def normalize_inline(value: str) -> str:
    return re.sub(r"\s+", " ", value).strip()


def normalize_placeholders(text: str) -> str:
    return PLACEHOLDER_NAME_RE.sub(
        lambda match: "[人物]" if not match.group(1) else f"[人物 {match.group(1)}]",
        text,
    )


def clean_question(value: Any) -> Tuple[str, bool]:
    text = clean_multiline(value)
    changed = False

    while True:
        original = text

        if len(text) >= 2 and (
            (text[0] == '"' and text[-1] == '"')
            or (text[0] == "“" and text[-1] == "”")
            or (text[0] == "「" and text[-1] == "」")
        ):
            text = text[1:-1].strip()
            changed = True

        if text[:1] in {'"', "“", "”", "「", "」"}:
            text = text[1:].lstrip()
            changed = True

        stray = STRAY_LEADING_RE.match(text)
        if stray:
            text = text[stray.end():].lstrip()
            changed = True

        unclosed_placeholder = UNCLOSED_PLACEHOLDER_RE.match(text)
        if unclosed_placeholder:
            text = text[unclosed_placeholder.end():].lstrip()
            changed = True

        parenthetical = LEADING_ZH_PAREN_RE.match(text)
        if parenthetical:
            text = text[parenthetical.end():].lstrip()
            changed = True

        bracket = LEADING_ZH_BRACKET_RE.match(text)
        if bracket:
            text = text[bracket.end():].lstrip()
            changed = True

        if text[:1] in {"(", "（"}:
            text = text[1:].lstrip()
            changed = True

        stripped_punctuation = re.sub(r"^[\s，,；;：:、]+", "", text)
        if stripped_punctuation != text:
            text = stripped_punctuation
            changed = True

        if text == original:
            break

    text = normalize_placeholders(text)
    return text.strip(), changed


def clean_answer(value: Any) -> str:
    text = clean_multiline(value)
    text = normalize_placeholders(text)
    text = SPEAKER_TAIL_RE.sub("", text).strip()
    return text


def cjk_count(text: str) -> int:
    return len(CJK_RE.findall(text))


def cjk_ratio(text: str) -> float:
    compact = re.sub(r"\s+", "", text)
    if not compact:
        return 0.0
    return cjk_count(compact) / len(compact)


def make_title(question: str) -> str:
    single_line = normalize_inline(question)
    first_sentence = re.split(r"(?<=[。！？!?])", single_line, maxsplit=1)[0]
    title = first_sentence[:MAX_TITLE_CHARS].strip(" ，。；：:;")
    return title or single_line[:MAX_TITLE_CHARS].strip()


def normalize_for_key(text: str) -> str:
    text = normalize_placeholders(text).lower()
    text = re.sub(r"\[人物\s*\d+\]", "[人物]", text)
    return re.sub(r"[\s，。！？；：,.!?;:、“”\"'（）()【】\[\]—\-_]+", "", text)


def make_question_key(question: str) -> str:
    return normalize_for_key(question)


def make_fingerprint(title: str, content: str) -> str:
    raw = normalize_for_key(title) + "\n" + normalize_for_key(content)
    return hashlib.sha256(raw.encode("utf-8")).hexdigest()


def is_junk_question(question: str) -> bool:
    if JUNK_QUESTION_RE.search(question):
        return True
    if JUNK_TOPIC_LINE_RE.match(normalize_inline(question)):
        return True
    return bool(re.fullmatch(r"[\s.。…\-—_=*#~·]+", question))


def empty_stats(dataset: Dict[str, Any]) -> Dict[str, Any]:
    return {
        "filename": dataset["filename"],
        "label": dataset["label"],
        "raw_rows": 0,
        "kept": 0,
        "empty_rows": 0,
        "too_short": 0,
        "too_long": 0,
        "low_chinese": 0,
        "metadata_cleaned": 0,
        "junk_question": 0,
    }


def validate_record(question: str, answer: str, stats: Dict[str, Any]) -> bool:
    if is_junk_question(question):
        stats["junk_question"] += 1
        return False

    q_cjk = cjk_count(question)
    a_cjk = cjk_count(answer)
    if q_cjk < MIN_QUESTION_CJK or a_cjk < MIN_ANSWER_CJK:
        stats["too_short"] += 1
        return False
    if q_cjk > MAX_QUESTION_CJK or a_cjk > MAX_ANSWER_CJK:
        stats["too_long"] += 1
        return False
    if cjk_ratio(question + answer) < MIN_CJK_RATIO:
        stats["low_chinese"] += 1
        return False
    return True


def load_dataset(dataset: Dict[str, Any], processed_at: str) -> Tuple[List[Dict[str, Any]], Dict[str, Any]]:
    csv_path = BASE_DIR / dataset["filename"]
    if not csv_path.is_file():
        raise FileNotFoundError(f"找不到文件：{csv_path}")

    records: List[Dict[str, Any]] = []
    stats = empty_stats(dataset)

    with csv_path.open("r", encoding="utf-8-sig", errors="replace", newline="") as handle:
        reader = csv.DictReader(handle)
        headers = set(reader.fieldnames or [])
        missing_columns = {"input", "output"} - headers
        if missing_columns:
            raise ValueError(
                f"{dataset['filename']} 缺少字段：{', '.join(sorted(missing_columns))}；"
                f"实际字段：{sorted(headers)}"
            )

        for row in reader:
            stats["raw_rows"] += 1
            question, metadata_cleaned = clean_question(row.get("input"))
            answer = clean_answer(row.get("output"))
            if metadata_cleaned:
                stats["metadata_cleaned"] += 1

            if not question or not answer:
                stats["empty_rows"] += 1
                continue
            if not validate_record(question, answer, stats):
                continue

            title = make_title(question)
            records.append(
                {
                    "title": title,
                    "content": answer,
                    "category": dataset["category"],
                    "tags": dataset["tags"],
                    "source": dataset["source"],
                    "status": "pending_sync",
                    "embedding_id": "",
                    "version": 1,
                    "create_time": processed_at,
                    "update_time": processed_at,
                    "_question_key": make_question_key(question),
                    "_fingerprint": make_fingerprint(title, answer),
                    "_answer_cjk": cjk_count(answer),
                    "_priority": dataset["priority"],
                    "_source_label": dataset["label"],
                    "_export_name": dataset["export_name"],
                }
            )
            stats["kept"] += 1

    return records, stats


def record_quality(record: Dict[str, Any]) -> Tuple[int, int, int]:
    answer_cjk = int(record["_answer_cjk"])
    return int(record["_priority"]), -abs(answer_cjk - TARGET_ANSWER_CJK), answer_cjk


def deduplicate(records: Iterable[Dict[str, Any]]) -> Tuple[List[Dict[str, Any]], Dict[str, int]]:
    pair_map: Dict[str, Dict[str, Any]] = {}
    exact_duplicates = 0
    for record in records:
        key = record["_fingerprint"]
        existing = pair_map.get(key)
        if existing is None:
            pair_map[key] = record
        else:
            exact_duplicates += 1
            if record_quality(record) > record_quality(existing):
                pair_map[key] = record

    question_map: Dict[str, Dict[str, Any]] = {}
    same_question_duplicates = 0
    for record in pair_map.values():
        key = record["_question_key"]
        existing = question_map.get(key)
        if existing is None:
            question_map[key] = record
        else:
            same_question_duplicates += 1
            if record_quality(record) > record_quality(existing):
                question_map[key] = record

    return list(question_map.values()), {
        "exact_duplicates": exact_duplicates,
        "same_question_duplicates": same_question_duplicates,
    }


def interleave_by_source(records: List[Dict[str, Any]]) -> List[Dict[str, Any]]:
    buckets: Dict[str, List[Dict[str, Any]]] = {}
    for record in records:
        buckets.setdefault(record["_source_label"], []).append(record)

    ordered: List[Dict[str, Any]] = []
    depth = 0
    while True:
        added = False
        for label in sorted(buckets):
            bucket = buckets[label]
            if depth < len(bucket):
                ordered.append(bucket[depth])
                added = True
        if not added:
            break
        depth += 1
    return ordered


def print_dataset_stats(stats: Dict[str, Any]) -> None:
    print(
        f"- {stats['filename']}: "
        f"原始 {stats['raw_rows']} | 保留 {stats['kept']} | "
        f"空行 {stats['empty_rows']} | 过短 {stats['too_short']} | "
        f"过长 {stats['too_long']} | 中文不足 {stats['low_chinese']} | "
        f"清理前缀 {stats['metadata_cleaned']} | 模板噪声 {stats['junk_question']}"
    )


def print_samples(records: List[Dict[str, Any]], limit: int) -> None:
    if limit <= 0:
        return
    print("\n========== 清洗样例 ==========")
    for index, record in enumerate(interleave_by_source(records)[:limit], start=1):
        answer = record["content"].replace("\n", " ")
        print(f"{index}. [{record['_source_label']}] {record['title']}")
        print(f"   回答：{answer[:180]}{'…' if len(answer) > 180 else ''}")


def exported_row(record: Dict[str, Any]) -> Dict[str, Any]:
    return {field: record.get(field, "") for field in EXPORT_FIELDS}


def write_csv(path: Path, records: List[Dict[str, Any]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8-sig", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=EXPORT_FIELDS, lineterminator="\n")
        writer.writeheader()
        for record in records:
            writer.writerow(exported_row(record))


def export_csv(records: List[Dict[str, Any]]) -> List[Path]:
    EXPORT_DIR.mkdir(parents=True, exist_ok=True)
    paths: List[Path] = []
    grouped: Dict[str, List[Dict[str, Any]]] = {}
    for record in records:
        grouped.setdefault(record["_export_name"], []).append(record)

    for export_name, group in grouped.items():
        path = EXPORT_DIR / export_name
        write_csv(path, group)
        paths.append(path)

    combined_path = EXPORT_DIR / "MentalChat16K_zh.knowledge_base.csv"
    write_csv(combined_path, interleave_by_source(records))
    paths.append(combined_path)
    return paths


def import_to_mysql(records: List[Dict[str, Any]]) -> Tuple[int, int]:
    if not records:
        return 0, 0

    try:
        import pymysql
        from pymysql.cursors import DictCursor
    except ImportError as exc:
        raise RuntimeError("执行写入前请先安装 pymysql：pip install pymysql") from exc

    config = dict(DB_CONFIG)
    config["cursorclass"] = DictCursor
    config["autocommit"] = False
    conn = pymysql.connect(**config)
    inserted = 0
    skipped_existing = 0

    try:
        with conn.cursor() as cursor:
            sources = sorted({record["source"] for record in records})
            placeholders = ",".join(["%s"] * len(sources))
            cursor.execute(
                f"SELECT title, content FROM `{TABLE_NAME}` WHERE source IN ({placeholders})",
                sources,
            )
            existing_fingerprints = {
                make_fingerprint(row.get("title", ""), row.get("content", ""))
                for row in cursor.fetchall()
            }

            rows_to_insert = []
            for record in records:
                if record["_fingerprint"] in existing_fingerprints:
                    skipped_existing += 1
                    continue
                rows_to_insert.append(tuple(record[field] for field in EXPORT_FIELDS))
                existing_fingerprints.add(record["_fingerprint"])

            insert_sql = f"""
                INSERT INTO `{TABLE_NAME}` (
                    title, content, category, tags, source, status,
                    embedding_id, version, create_time, update_time
                ) VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s)
            """
            for start in range(0, len(rows_to_insert), BATCH_SIZE):
                batch = rows_to_insert[start:start + BATCH_SIZE]
                cursor.executemany(insert_sql, batch)
                inserted += len(batch)

        conn.commit()
        return inserted, skipped_existing
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="清洗汉化 MentalChat16K 并转换为 knowledge_base 格式")
    parser.add_argument("--execute", action="store_true", help="真正写入 MySQL")
    parser.add_argument("--export", action="store_true", help="导出 knowledge_base 格式 CSV")
    parser.add_argument("--limit", type=int, default=0, help="最多处理多少条，0 表示不限制")
    parser.add_argument("--samples", type=int, default=3, help="预览样例数量")
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    processed_at = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
    all_records: List[Dict[str, Any]] = []
    stats_list: List[Dict[str, Any]] = []

    for dataset in DATASETS:
        records, stats = load_dataset(dataset, processed_at)
        all_records.extend(records)
        stats_list.append(stats)

    deduped_records, dedupe_stats = deduplicate(all_records)
    deduped_records.sort(key=lambda record: (-int(record["_priority"]), record["title"]))

    if args.limit and args.limit > 0:
        deduped_records = interleave_by_source(deduped_records)[:args.limit]

    print("========== 汉化数据清洗统计 ==========")
    for stats in stats_list:
        print_dataset_stats(stats)
    print(
        f"\n去重结果：精确保留 {len(deduped_records)} 条 | "
        f"完全相同记录 {dedupe_stats['exact_duplicates']} 条 | "
        f"重复问题 {dedupe_stats['same_question_duplicates']} 条"
    )
    print("目标字段：title, content, category, tags, source, status, embedding_id, version, create_time, update_time")
    print("格式映射：title=中文问题；content=中文回答；source=external_dataset；status=pending_sync。")
    print_samples(deduped_records, max(0, args.samples))

    if args.export:
        paths = export_csv(deduped_records)
        print("\n========== 导出结果 ==========")
        for path in paths:
            print(path)

    if not args.execute:
        print("\n当前没有连接或修改 MySQL。")
        if not args.export:
            print("如需生成 knowledge_base 格式 CSV，请添加 --export。")
        print("确认结果后，可执行：python import_mentalchat_to_mysql.py --execute")
        return 0

    if not deduped_records:
        print("\n没有可导入的记录。")
        return 0

    print(f"\n开始写入 MySQL，共 {len(deduped_records)} 条……")
    inserted, skipped = import_to_mysql(deduped_records)
    print("\n========== 导入结果 ==========")
    print(f"本次新增：{inserted} 条")
    print(f"数据库中已存在、已跳过：{skipped} 条")
    print("新记录状态为 pending_sync，尚未生成 Embedding 或写入 Chroma。")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (FileNotFoundError, ValueError, RuntimeError) as error:
        print(f"错误：{error}", file=sys.stderr)
        raise SystemExit(1)