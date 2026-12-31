package az.pekstudios.pekapex.core.data.file

/** The file can't be used. The app then keeps the last good one. */
class BrokenCalendarFileException(message: String, cause: Throwable? = null) : Exception(message, cause)
