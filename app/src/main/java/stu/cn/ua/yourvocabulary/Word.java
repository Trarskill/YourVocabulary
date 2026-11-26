package stu.cn.ua.yourvocabulary;

import android.os.Parcel;
import android.os.Parcelable;

public class Word implements Parcelable {
    private String original;
    private String translation;
    private String language;

    // Обов'язковий порожній конструктор для Firebase Firestore
    public Word() {
    }

    public Word(String original, String translation) {
        this.original = original;
        this.translation = translation;
    }

    public Word(String original, String translation, String language) {
        this.original = original;
        this.translation = translation;
        this.language = language;
    }

    protected Word(Parcel in) {
        original = in.readString();
        translation = in.readString();
        language = in.readString();
    }

    public static final Creator<Word> CREATOR = new Creator<Word>() {
        @Override
        public Word createFromParcel(Parcel in) {
            return new Word(in);
        }

        @Override
        public Word[] newArray(int size) {
            return new Word[size];
        }
    };

    public String getOriginal() {
        return original;
    }

    public void setOriginal(String original) {
        this.original = original;
    }

    public String getTranslation() {
        return translation;
    }

    public void setTranslation(String translation) {
        this.translation = translation;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(original);
        dest.writeString(translation);
        dest.writeString(language);
    }
}