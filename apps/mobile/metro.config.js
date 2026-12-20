const path = require('node:path');

module.exports = {
  watchFolders: [path.resolve(__dirname, '../../packages/core-sdk')],
  resolver: {
    nodeModulesPaths: [
      path.resolve(__dirname, 'node_modules'),
      path.resolve(__dirname, '../../node_modules'),
    ],
  },
};
