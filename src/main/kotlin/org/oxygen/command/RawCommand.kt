package org.oxygen.command

abstract class RawCommand() : Command() {
    abstract fun run(): Boolean
}