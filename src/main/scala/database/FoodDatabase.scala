package database
import models.*
import scala.collection.mutable


class Database[T](val name: String) {
  private val items = mutable.ListBuffer[T]()

  def add(item: T): Unit = items += item
  def remove(item: T): Boolean = items.remove(items.indexOf(item)) != null
  def getAll: List[T] = items.toList
  def size: Int = items.size
  def clear(): Unit = items.clear()
}

class FoodDatabase ()