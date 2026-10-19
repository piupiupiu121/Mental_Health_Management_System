
# -*- coding: utf-8 -*-
"""
MindBridge RAG 检索召回测试脚本

依赖安装：
pip install requests pandas

测试集：
rag_recall_testset_200.csv

自动生成：
rag_recall_results.csv
rag_recall_summary.json
"""

import os
import json
from pathlib import Path

import pandas as pd
import requests


# ==================== 配置区 ====================

BASE_DIR = Path(__file__).resolve().parent

# 使用新的 200 条测试集
TESTSET = BASE_DIR / "rag_recall_testset_200.csv"

# 测试结果文件，运行时自动生成
RESULTS = BASE_DIR / "rag_recall_results.csv"
SUMMARY = BASE_DIR / "rag_recall_summary.json"

# MindBridge 实际检索接口
RAG_URL = os.getenv(
    "RAG_URL",
    "http://127.0.0.1:5000/retrieve"
)

# 测试不同的 Top-K
TOP_KS = [1, 3, 5, 10]

TIMEOUT = 60


# ==================== 请求检索接口 ====================

def build_payload(query, top_k):
    """构造检索请求参数。"""
    return {
        "query": query,
        "top_k": top_k
    }


def retrieve(query, top_k):
    """调用真实的 RAG 检索接口。"""
    response = requests.post(
        RAG_URL,
        json=build_payload(query, top_k),
        timeout=TIMEOUT
    )

    response.raise_for_status()
    data = response.json()

    if not isinstance(data, dict):
        raise ValueError(f"接口返回格式错误：{data}")

    if "error" in data:
        raise ValueError(f"检索接口返回错误：{data['error']}")

    documents = data.get("documents", [])
    metadatas = data.get("metadatas", [])

    if not isinstance(documents, list):
        raise ValueError("'documents' 字段不是列表")

    if not isinstance(metadatas, list):
        metadatas = []

    # 你的接口返回 documents 和 metadatas 两个并列列表。
    # 将它们组合，方便后续统计和保存结果。
    results = []

    for i, document in enumerate(documents):
        metadata = (
            metadatas[i]
            if i < len(metadatas)
            and isinstance(metadatas[i], dict)
            else {}
        )

        results.append({
            "content": document if isinstance(document, str) else str(document),
            "metadata": metadata
        })

    return results[:top_k]


# ==================== 文档处理 ====================

def get_text(doc):
    """提取检索结果的文本内容。"""
    if isinstance(doc, str):
        return doc

    if not isinstance(doc, dict):
        return str(doc)

    parts = []

    content = doc.get("content", "")
    if isinstance(content, str):
        parts.append(content)

    metadata = doc.get("metadata", {})
    if isinstance(metadata, dict):
        for key in ("title", "category"):
            value = metadata.get(key, "")
            if isinstance(value, str) and value:
                parts.append(value)

    return "\n".join(parts)


def get_title(doc):
    """获取文档标题。"""
    if isinstance(doc, dict):
        metadata = doc.get("metadata", {})
        if isinstance(metadata, dict):
            return str(metadata.get("title", ""))

    return ""


# ==================== 关键词代理评估 ====================

def keyword_proxy(docs, expected_keywords):
    """
    关键词代理评估：
    1. Hit：至少命中一个预期关键词。
    2. Coverage：命中关键词数量 / 预期关键词总数。

    注意：这不是严格的人工标注 Recall@K。
    """
    keywords = [
        keyword.strip()
        for keyword in str(expected_keywords).split(";")
        if keyword.strip()
    ]

    retrieved_text = "\n".join(
        get_text(doc) for doc in docs
    ).casefold()

    hit_keywords = [
        keyword
        for keyword in keywords
        if keyword.casefold() in retrieved_text
    ]

    hit = bool(hit_keywords)

    coverage = (
        len(hit_keywords) / len(keywords)
        if keywords
        else 0.0
    )

    return hit, coverage, hit_keywords


# ==================== 主测试流程 ====================

def main():
    if not TESTSET.exists():
        raise FileNotFoundError(
            f"找不到测试集：{TESTSET}\n"
            "请将 rag_recall_testset_200.csv "
            "与 test_rag_recall.py 放在同一个文件夹。"
        )

    df = pd.read_csv(TESTSET, encoding="utf-8-sig")

    required_columns = {
        "test_id",
        "query",
        "expected_keywords"
    }

    missing_columns = required_columns - set(df.columns)

    if missing_columns:
        raise ValueError(
            f"测试集缺少必要字段：{sorted(missing_columns)}"
        )

    print("=" * 60)
    print("MindBridge RAG 检索测试")
    print(f"测试集：{TESTSET.name}")
    print(f"测试题数：{len(df)}")
    print(f"检索接口：{RAG_URL}")
    print(f"Top-K：{TOP_KS}")
    print("=" * 60)

    output = []
    errors = []

    for index, row in df.iterrows():
        query = str(row["query"])
        test_id = str(row["test_id"])

        print(
            f"[{index + 1}/{len(df)}] "
            f"{test_id}: {query}"
        )

        try:
            # 每道题只请求一次 Top-10，
            # 再截取前 1、3、5、10 条计算指标。
            ranked_docs = retrieve(
                query,
                max(TOP_KS)
            )

            for k in TOP_KS:
                docs = ranked_docs[:k]

                hit, coverage, hit_keywords = keyword_proxy(
                    docs,
                    row["expected_keywords"]
                )

                output.append({
                    "test_id": test_id,
                    "query": query,
                    "category": row.get("category", ""),
                    "query_type": row.get("query_type", ""),
                    "difficulty": row.get("difficulty", ""),
                    "k": k,
                    "returned_count": len(docs),
                    "keyword_hit": int(hit),
                    "keyword_coverage_proxy": round(
                        coverage, 4
                    ),
                    "hit_keywords": ";".join(hit_keywords),
                    "retrieved_titles": " || ".join(
                        get_title(doc) for doc in docs
                    ),
                    "retrieved_results": " || ".join(
                        get_text(doc).replace("\n", " ")[:300]
                        for doc in docs
                    ),
                    "error": ""
                })

        except Exception as exc:
            message = f"{type(exc).__name__}: {exc}"

            errors.append({
                "test_id": test_id,
                "query": query,
                "error": message
            })

            print(f"  ERROR: {message}")

            for k in TOP_KS:
                output.append({
                    "test_id": test_id,
                    "query": query,
                    "category": row.get("category", ""),
                    "query_type": row.get("query_type", ""),
                    "difficulty": row.get("difficulty", ""),
                    "k": k,
                    "returned_count": 0,
                    "keyword_hit": 0,
                    "keyword_coverage_proxy": 0,
                    "hit_keywords": "",
                    "retrieved_titles": "",
                    "retrieved_results": "",
                    "error": message
                })

    # ==================== 保存逐题结果 ====================

    result_df = pd.DataFrame(output)
    result_df.to_csv(
        RESULTS,
        index=False,
        encoding="utf-8-sig"
    )

    # ==================== 汇总指标 ====================

    summary = {
        "rag_url": RAG_URL,
        "testset": TESTSET.name,
        "test_count": len(df),
        "error_count": len(errors),
        "note": (
            "关键词代理指标不等于严格 Recall@K。"
            "严格 Recall@K 需要为每条 query 标注相关文档 ID。"
            "接口请求失败的题目会记录在 errors 中，"
            "计算总体指标时应注意失败题目的影响。"
        ),
        "metrics": {},
        "errors": errors
    }

    for k in TOP_KS:
        subset = result_df[result_df["k"] == k]

        # 请求成功的题目才参与指标计算，
        # 避免把接口故障直接当成检索质量差。
        valid = subset[subset["error"] == ""]

        if len(valid) == 0:
            hit_rate = None
            coverage_rate = None
        else:
            hit_rate = round(
                float(valid["keyword_hit"].mean()), 4
            )
            coverage_rate = round(
                float(valid["keyword_coverage_proxy"].mean()),
                4
            )

        summary["metrics"][f"HitRate@{k}_keyword_proxy"] = hit_rate
        summary["metrics"][f"KeywordCoverage@{k}_proxy"] = coverage_rate
        summary["metrics"][f"SuccessfulQueries@{k}"] = int(len(valid))

    SUMMARY.write_text(
        json.dumps(summary, ensure_ascii=False, indent=2),
        encoding="utf-8"
    )

    # ==================== 输出结果 ====================

    print("\n" + "=" * 60)
    print("测试完成")
    print("=" * 60)

    for k in TOP_KS:
        hit_rate = summary["metrics"][
            f"HitRate@{k}_keyword_proxy"
        ]
        coverage_rate = summary["metrics"][
            f"KeywordCoverage@{k}_proxy"
        ]

        print(f"\nTop-{k}")
        print(f"  关键词命中率：{hit_rate}")
        print(f"  关键词覆盖率：{coverage_rate}")

    print(f"\n测试题总数：{len(df)}")
    print(f"接口错误数：{len(errors)}")
    print(f"逐题结果：{RESULTS}")
    print(f"汇总结果：{SUMMARY}")


if __name__ == "__main__":
    main()
