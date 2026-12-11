import Shared

extension MediaItem {
    var itemId: String { id as! String }
    var sourceIdString: String { sourceId as! String }
}

extension Library {
    var libraryId: String { id as! String }
    var sourceIdString: String { sourceId as! String }
}

extension ServerSection {
    var sourceIdString: String { sourceId as! String }
}
