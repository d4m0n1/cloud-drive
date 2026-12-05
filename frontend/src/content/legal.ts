import type { Locale } from "@/locales/locale"

const terms = {
  ru: [
    "cloud-drive — личный проект для хранения файлов. Регистрируясь, вы создаёте аккаунт и можете загружать свои файлы.",
    "Не загружайте файлы, если у вас нет на это права.",
    "Неподтверждённый аккаунт удаляется через 24 часа вместе с файлами. Подтверждённый аккаунт и его файлы удаляются, когда вы сами удаляете аккаунт.",
  ],
  en: [
    "cloud-drive is a personal project for storing files. By registering, you create an account and can upload your own files.",
    "Do not upload files unless you have the right to do so.",
    "An unconfirmed account is deleted after 24 hours, together with its files. A confirmed account and its files are deleted when you delete the account yourself.",
  ],
}

const privacy = {
  ru: [
    "Мы храним почту, ник и хеш пароля. Сам пароль не хранится.",
    "Файлы лежат в объектном хранилище. В базе только сведения о них: имя, размер и даты.",
    "Эти данные нужны, чтобы дать вам доступ к вашим файлам. Мы их не продаём.",
  ],
  en: [
    "We store the email, the nickname, and a hash of the password. The password itself is not stored.",
    "Files are kept in object storage. The database only stores details about them: name, size, and dates.",
    "This data is used to give you access to your files. We do not sell it.",
  ],
}

export function legalParagraphs(locale: Locale, document: "terms" | "privacy") {
  const source = document === "terms" ? terms : privacy
  return source[locale]
}
