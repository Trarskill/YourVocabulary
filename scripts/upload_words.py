import json
import firebase_admin
from firebase_admin import credentials, firestore

cred = credentials.Certificate("serviceAccountKey.json")
firebase_admin.initialize_app(cred)
db = firestore.client()

def upload_dictionary(json_path: str):
    with open(json_path, "r", encoding="utf-8") as file:
        words = json.load(file)

    batch = db.batch()
    collection_ref = db.collection("words")

    for item in words:
        doc_id = f"{item['language']}_{item['original'].lower()}"
        doc_ref = collection_ref.document(doc_id)
        batch.set(doc_ref, {
            "original": item["original"],
            "translation": item["translation"],
            "language": item["language"]
        })

    batch.commit()
    print(f"Успішно завантажено {len(words)} слів у колекцію 'words'.")

if __name__ == "__main__":
    upload_dictionary("words.json")