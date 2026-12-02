package com.arkhins.nihonjo.core

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlSchema

class CustomVersionSqlSchema(
    override val version: Long,
    schema: SqlSchema<QueryResult.Value<Unit>>
) : SqlSchema<QueryResult.Value<Unit>> by schema