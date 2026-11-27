import os
import json
import uuid
import shutil
from datetime import datetime
from typing import List, Dict, Any, Optional

from dotenv import load_dotenv
from langchain_core.documents import Document
from langchain_core.prompts import ChatPromptTemplate
from langchain_core.output_parsers import StrOutputParser
from langchain_core.runnables import RunnablePassthrough
from langchain_openai import OpenAIEmbeddings, ChatOpenAI
from langchain_community.document_loaders import PyPDFLoader, Docx2txtLoader
from langchain_community.vectorstores import FAISS
from langchain_community.vectorstores.utils import DistanceStrategy
from langchain_experimental.text_splitter import SemanticChunker
from langchain_text_splitters import RecursiveCharacterTextSplitter
from src.config import BASE_DIR

PROJECT_ROOT = os.path.dirname(BASE_DIR)

KNOWLEDGE_DIR = os.path.join(BASE_DIR, "knowledge_docs")
VECTOR_STORE_DIR = os.path.join(BASE_DIR, "vector_store")
FAISS_INDEX_DIR = os.path.join(VECTOR_STORE_DIR, "faiss_index")
META_FILE_PATH = os.path.join(VECTOR_STORE_DIR, "documents_meta.json")

ALLOWED_EXTENSIONS = {".pdf", ".docx"}
EMBEDDING_MODEL = "text-embedding-3-small"
DEFAULT_CHAT_MODEL = "gpt-4o-mini"

os.makedirs(KNOWLEDGE_DIR, exist_ok=True)
os.makedirs(VECTOR_STORE_DIR, exist_ok=True)


def _load_env() -> str:
    load_dotenv(os.path.join(BASE_DIR, ".env"), override=True)
    load_dotenv(os.path.join(PROJECT_ROOT, "backend", ".env"), override=True)
    api_key = os.getenv("OPENAI_API_KEY", "").strip()
    if not api_key or api_key.startswith("your_"):
        raise ValueError("Chưa cấu hình OPENAI_API_KEY trong file .env.")
    return api_key


def _get_embeddings() -> OpenAIEmbeddings:
    api_key = _load_env()
    return OpenAIEmbeddings(
        model=EMBEDDING_MODEL,
        api_key=api_key,
        chunk_size=1000
    )


def _get_llm() -> ChatOpenAI:
    api_key = _load_env()
    model_name = os.getenv("OPENAI_CHAT_MODEL", DEFAULT_CHAT_MODEL).strip() or DEFAULT_CHAT_MODEL
    return ChatOpenAI(model=model_name, temperature=0, api_key=api_key)


def _read_meta() -> List[Dict[str, Any]]:
    if not os.path.exists(META_FILE_PATH):
        return []
    try:
        with open(META_FILE_PATH, "r", encoding="utf-8") as f:
            data = json.load(f)
            return data if isinstance(data, list) else []
    except Exception:
        return []


def _write_meta(items: List[Dict[str, Any]]) -> None:
    with open(META_FILE_PATH, "w", encoding="utf-8") as f:
        json.dump(items, f, ensure_ascii=False, indent=2)


def _load_document_file(file_path: str, original_filename: str) -> List[Document]:
    ext = os.path.splitext(original_filename)[1].lower()
    if ext == ".pdf":
        loader = PyPDFLoader(file_path)
        docs = loader.load()
    elif ext == ".docx":
        loader = Docx2txtLoader(file_path)
        docs = loader.load()
    else:
        raise ValueError("Chỉ hỗ trợ định dạng file PDF (.pdf) và Word (.docx).")

    cleaned_docs: List[Document] = []
    for idx, doc in enumerate(docs):
        content = (doc.page_content or "").strip()
        if not content:
            continue
        page_num = doc.metadata.get("page")
        page_label = (int(page_num) + 1) if isinstance(page_num, int) else (idx + 1)
        doc.metadata["source"] = original_filename
        doc.metadata["page"] = page_label
        cleaned_docs.append(doc)

    return cleaned_docs


def _split_documents_semantic(docs: List[Document], embeddings: OpenAIEmbeddings) -> List[Document]:
    grouped_docs: List[Document] = []
    batch_pages = 15 if len(docs) > 15 else 1

    for i in range(0, len(docs), batch_pages):
        slice_docs = docs[i:i + batch_pages]
        start_page = slice_docs[0].metadata.get("page", i + 1)
        end_page = slice_docs[-1].metadata.get("page", i + len(slice_docs))
        page_label = f"{start_page}" if start_page == end_page else f"{start_page}-{end_page}"
        combined_text = "\n\n".join(d.page_content for d in slice_docs if d.page_content)
        grouped_docs.append(Document(
            page_content=combined_text,
            metadata={
                "source": slice_docs[0].metadata.get("source", ""),
                "page": page_label
            }
        ))

    text_splitter = SemanticChunker(
        embeddings=embeddings,
        breakpoint_threshold_type="percentile",
        breakpoint_threshold_amount=85,
        min_chunk_size=350
    )
    try:
        raw_splits = text_splitter.split_documents(grouped_docs)
        if raw_splits:
            max_splitter = RecursiveCharacterTextSplitter(
                chunk_size=1500,
                chunk_overlap=200,
                strip_whitespace=True
            )
            final_splits: List[Document] = []
            for s in raw_splits:
                if len(s.page_content) > 2500:
                    final_splits.extend(max_splitter.split_documents([s]))
                elif s.page_content.strip():
                    final_splits.append(s)
            if final_splits:
                return final_splits
    except Exception as e:
        print(f"SemanticChunker fallback: {e}")

    fallback_splitter = RecursiveCharacterTextSplitter(
        chunk_size=1200,
        chunk_overlap=200,
        add_start_index=True,
        strip_whitespace=True
    )
    return fallback_splitter.split_documents(docs)


def _load_vectorstore(embeddings: OpenAIEmbeddings) -> Optional[FAISS]:
    index_file = os.path.join(FAISS_INDEX_DIR, "index.faiss")
    if not os.path.exists(index_file):
        return None
    return FAISS.load_local(
        FAISS_INDEX_DIR,
        embeddings,
        allow_dangerous_deserialization=True,
        distance_strategy=DistanceStrategy.COSINE
    )


def list_rag_documents() -> List[Dict[str, Any]]:
    docs = _read_meta()
    docs.sort(key=lambda x: x.get("uploadedAt", ""), reverse=True)
    return [
        {
            "id": d.get("id"),
            "filename": d.get("filename"),
            "fileType": d.get("fileType"),
            "fileSize": d.get("fileSize"),
            "chunkCount": d.get("chunkCount"),
            "pageCount": d.get("pageCount"),
            "uploadedAt": d.get("uploadedAt")
        }
        for d in docs
    ]


def ingest_document(file_bytes: bytes, original_filename: str) -> Dict[str, Any]:
    if not original_filename:
        raise ValueError("Tên file không hợp lệ.")

    ext = os.path.splitext(original_filename)[1].lower()
    if ext not in ALLOWED_EXTENSIONS:
        raise ValueError("Hệ thống chỉ chấp nhận file PDF (.pdf) hoặc Word (.docx).")

    embeddings = _get_embeddings()

    doc_id = str(uuid.uuid4())
    safe_name = f"{doc_id}{ext}"
    stored_path = os.path.join(KNOWLEDGE_DIR, safe_name)

    with open(stored_path, "wb") as f:
        f.write(file_bytes)

    try:
        raw_docs = _load_document_file(stored_path, original_filename)
        if not raw_docs:
            raise ValueError("Không trích xuất được nội dung văn bản từ tài liệu này.")

        splits = _split_documents_semantic(raw_docs, embeddings)
        if not splits:
            raise ValueError("Tài liệu quá ngắn hoặc rỗng sau khi phân đoạn.")

        chunk_ids: List[str] = []
        for idx, chunk in enumerate(splits):
            chunk_id = f"{doc_id}_{idx}"
            page = chunk.metadata.get("page", 1)
            chunk.metadata["doc_id"] = doc_id
            chunk.metadata["source"] = original_filename
            chunk.metadata["page"] = page
            chunk.metadata["chunk_index"] = idx
            chunk.page_content = f"[Nguồn: {original_filename} | Trang {page}]\n{chunk.page_content.strip()}"
            chunk_ids.append(chunk_id)

        vectorstore = _load_vectorstore(embeddings)
        if vectorstore is None:
            vectorstore = FAISS.from_documents(
                documents=splits,
                embedding=embeddings,
                ids=chunk_ids,
                distance_strategy=DistanceStrategy.COSINE
            )
        else:
            vectorstore.add_documents(documents=splits, ids=chunk_ids)

        os.makedirs(FAISS_INDEX_DIR, exist_ok=True)
        vectorstore.save_local(FAISS_INDEX_DIR)

        doc_meta = {
            "id": doc_id,
            "filename": original_filename,
            "storedName": safe_name,
            "fileType": ext.replace(".", "").upper(),
            "fileSize": len(file_bytes),
            "chunkCount": len(splits),
            "pageCount": len(raw_docs),
            "chunkIds": chunk_ids,
            "uploadedAt": datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        }

        meta_list = _read_meta()
        meta_list.append(doc_meta)
        _write_meta(meta_list)

        return {
            "id": doc_meta["id"],
            "filename": doc_meta["filename"],
            "fileType": doc_meta["fileType"],
            "fileSize": doc_meta["fileSize"],
            "chunkCount": doc_meta["chunkCount"],
            "pageCount": doc_meta["pageCount"],
            "uploadedAt": doc_meta["uploadedAt"]
        }
    except Exception as e:
        if os.path.exists(stored_path):
            os.remove(stored_path)
        raise e


def delete_rag_document(doc_id: str) -> bool:
    meta_list = _read_meta()
    target = next((item for item in meta_list if item.get("id") == doc_id), None)
    if not target:
        return False

    stored_path = os.path.join(KNOWLEDGE_DIR, target.get("storedName", ""))
    if os.path.exists(stored_path):
        try:
            os.remove(stored_path)
        except Exception:
            pass

    remaining = [item for item in meta_list if item.get("id") != doc_id]
    _write_meta(remaining)

    if not remaining:
        if os.path.exists(FAISS_INDEX_DIR):
            shutil.rmtree(FAISS_INDEX_DIR, ignore_errors=True)
        return True

    try:
        embeddings = _get_embeddings()
        vectorstore = _load_vectorstore(embeddings)
        chunk_ids = target.get("chunkIds", [])
        if vectorstore is not None and chunk_ids:
            vectorstore.delete(chunk_ids)
            vectorstore.save_local(FAISS_INDEX_DIR)
    except Exception as e:
        print(f"Lỗi cập nhật FAISS khi xóa tài liệu {doc_id}: {e}")

    return True


def ask_rag_chatbot(
    question: str,
    health_context: str = "",
    chat_history: str = ""
) -> Dict[str, Any]:
    embeddings = _get_embeddings()
    llm = _get_llm()

    vectorstore = _load_vectorstore(embeddings)
    retrieved_docs: List[Document] = []
    sources: List[str] = []

    if vectorstore is not None:
        retriever = vectorstore.as_retriever(
            search_type="similarity_score_threshold",
            search_kwargs={"k": 5, "score_threshold": 0.2}
        )
        try:
            retrieved_docs = retriever.invoke(question)
        except Exception:
            retrieved_docs = vectorstore.similarity_search(question, k=5)

    for doc in retrieved_docs:
        src_name = doc.metadata.get("source", "Tài liệu nội bộ")
        page = doc.metadata.get("page")
        label = f"{src_name} (Trang {page})" if page else src_name
        if label not in sources:
            sources.append(label)

    context_text = (
        "\n\n---\n\n".join(doc.page_content for doc in retrieved_docs)
        if retrieved_docs
        else "Chưa có đoạn tài liệu nội bộ nào khớp trực tiếp với câu hỏi này."
    )

    template = (
        "Bạn là trợ lý tư vấn sức khỏe AI nghiêm ngặt của hệ thống Hồ sơ Sức khỏe Điện tử.\n"
        "Hãy tuân thủ các quy tắc sau:\n"
        "1. Ưu tiên sử dụng ngữ cảnh từ TÀI LIỆU Y KHOA NỘI BỘ dưới đây kết hợp với THÔNG TIN HỒ SƠ BỆNH NHÂN để trả lời câu hỏi.\n"
        "2. Không tự bịa đặt số liệu y khoa hoặc kê đơn thuốc mới ngoài tài liệu và hồ sơ hiện có. Nếu không đủ thông tin trong tài liệu và hồ sơ, hãy nói rõ phần nào chưa đủ dữ liệu.\n"
        "3. Lưu ý tiền sử dị ứng, bệnh lý nền và các chỉ số bất thường trong hồ sơ của người dùng.\n"
        "4. Trích dẫn nguồn tài liệu đã sử dụng (nếu có dùng thông tin từ tài liệu nội bộ).\n\n"
        "=== TÀI LIỆU Y KHOA NỘI BỘ (RAG CONTEXT) ===\n"
        "{context}\n\n"
        "=== THÔNG TIN HỒ SƠ BỆNH NHÂN ===\n"
        "{health_profile}\n\n"
        "=== LỊCH SỬ HỘI THOẠI GẦN ĐÂY ===\n"
        "{chat_history}\n\n"
        "=== CÂU HỎI CỦA NGƯỜI DÙNG ===\n"
        "{question}\n\n"
        "Trả về kết quả DUY NHẤT dưới dạng JSON hợp lệ (không bọc trong markdown code block) theo đúng cấu trúc:\n"
        "{{\n"
        '  "answer": "Nội dung tư vấn chi tiết bằng tiếng Việt, dễ đọc, có xuống dòng \\n giữa các ý...",\n'
        '  "recommendations": ["Gợi ý hành động 1", "Gợi ý hành động 2"],\n'
        '  "warningSigns": ["Dấu hiệu cảnh báo cần lưu ý (nếu có)"],\n'
        '  "seekMedicalHelp": false,\n'
        '  "disclaimer": "Thông tin chỉ mang tính tham khảo, không thay thế chẩn đoán của bác sĩ chuyên khoa."\n'
        "}}"
    )

    chat_prompt_template = ChatPromptTemplate.from_template(template)

    rag_chain = (
        {
            "context": lambda _: context_text,
            "health_profile": lambda _: health_context or "Chưa có thông tin hồ sơ.",
            "chat_history": lambda _: chat_history or "Chưa có lịch sử hội thoại.",
            "question": RunnablePassthrough()
        }
        | chat_prompt_template
        | llm
        | StrOutputParser()
    )

    raw_output = rag_chain.invoke(question)
    parsed = _parse_json_output(raw_output)
    parsed["sources"] = sources
    return parsed


def _parse_json_output(raw_text: str) -> Dict[str, Any]:
    cleaned = (raw_text or "").strip()
    if cleaned.startswith("```"):
        lines = cleaned.splitlines()
        if lines and lines[0].startswith("```"):
            lines = lines[1:]
        if lines and lines[-1].strip().startswith("```"):
            lines = lines[:-1]
        cleaned = "\n".join(lines).strip()

    first_brace = cleaned.find("{")
    last_brace = cleaned.rfind("}")
    if first_brace >= 0 and last_brace > first_brace:
        cleaned = cleaned[first_brace:last_brace + 1]

    try:
        data = json.loads(cleaned)
        return {
            "answer": str(data.get("answer") or "AI chưa trả về nội dung rõ ràng."),
            "recommendations": data.get("recommendations") if isinstance(data.get("recommendations"), list) else [],
            "warningSigns": data.get("warningSigns") if isinstance(data.get("warningSigns"), list) else [],
            "seekMedicalHelp": bool(data.get("seekMedicalHelp", False)),
            "disclaimer": str(data.get("disclaimer") or "Thông tin chỉ mang tính tham khảo, không thay thế bác sĩ.")
        }
    except Exception:
        return {
            "answer": raw_text.strip() if raw_text else "Không nhận được phản hồi từ mô hình.",
            "recommendations": [],
            "warningSigns": [],
            "seekMedicalHelp": False,
            "disclaimer": "Thông tin chỉ mang tính tham khảo, không thay thế bác sĩ."
        }
