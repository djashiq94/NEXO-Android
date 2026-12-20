'use strict';

const appwrite = require('node-appwrite');
const { createHandler } = require('./profile-api');

module.exports = createHandler({
  Account: appwrite.Account,
  Client: appwrite.Client,
  TablesDB: appwrite.TablesDB,
});
